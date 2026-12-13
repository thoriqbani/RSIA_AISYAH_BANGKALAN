//package bridging;
//
//import fungsi.akses;
//import org.apache.hc.client5.http.classic.methods.HttpPut;
//import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
//import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
//import org.apache.hc.client5.http.impl.classic.HttpClients;
//import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
//import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
//import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactoryBuilder;
//import org.apache.hc.client5.http.ssl.TrustAllStrategy;
//import org.apache.hc.core5.http.HttpEntity;
//import org.apache.hc.core5.ssl.SSLContextBuilder;
//import javax.net.ssl.SSLContext;
//import java.io.File;
//import java.io.IOException;
//import java.nio.file.Files;
//import java.util.Base64;
//import org.apache.hc.client5.http.entity.EntityBuilder;
//import org.apache.hc.core5.http.ContentType;
//
//import fungsi.koneksiDB;
//import fungsi.sekuel;
//import java.time.LocalDateTime;
//import java.time.LocalDate;
//import java.time.format.DateTimeFormatter;
//import java.net.URLEncoder;
//import java.nio.charset.StandardCharsets;
//
//// Import untuk method-method tambahan
//import javax.swing.*;
//import java.awt.*;
//import java.sql.PreparedStatement;
//import java.sql.SQLException;
//import java.sql.Connection;
//
//public class UploadPDFTte {
//
//    private final String fileName;
//    private final String sep, norawat, kode, inacbg;
//    private final String tanggal, tanggaljam;
//    private final String username = koneksiDB.USERNEXTCLOUD();
//    private final String password = koneksiDB.PASNEXTCLOUD();
//    private final String baseUrl = koneksiDB.URLNEXTCLOUD() + username + "/";
//    private final sekuel Sequel = new sekuel();
//    
//    // Connection untuk database operations
//    private Connection koneksi;
//    
//    // Tambahkan variable untuk menyimpan path
//    private String uploadedPath = "";
//
//    public UploadPDFTte(String fileName, String sep, String tanggal, String norawat, String kode, String tanggaljam, String inacbg) {
//        this.fileName = fileName;
//        this.sep = sanitizePath(sep);  // Sanitize SEP
//        this.tanggal = tanggal;
//        this.norawat = norawat;
//        this.kode = sanitizePath(kode);  // Sanitize kode dokter
//        this.tanggaljam = convertToMySQLDateTime(tanggaljam);  // Convert format datetime
//        this.inacbg = inacbg;
//    }
//    
//    // Constructor dengan koneksi database untuk method tambahan
//    public UploadPDFTte(String fileName, String sep, String tanggal, String norawat, String kode, String tanggaljam, String inacbg, Connection koneksi) {
//        this(fileName, sep, tanggal, norawat, kode, tanggaljam, inacbg);
//        this.koneksi = koneksi;
//    }
//
//    public void upload() {
//        try {
//            SSLContext sslContext = SSLContextBuilder.create()
//                    .loadTrustMaterial(TrustAllStrategy.INSTANCE)
//                    .build();
//
//            SSLConnectionSocketFactory sslSocketFactory = SSLConnectionSocketFactoryBuilder.create()
//                    .setSslContext(sslContext)
//                    .build();
//
//            try ( CloseableHttpClient httpClient = HttpClients.custom()
//                    .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
//                            .setSSLSocketFactory(sslSocketFactory)
//                            .build())
//                    .build()) {
//
//                // Ambil status rawat dari tabel bridging_sep
//                String statusRawat = Sequel.cariIsi(
//                        "SELECT CASE jnspelayanan WHEN '1' THEN 'Rawat-Inap' WHEN '2' THEN 'Rawat-Jalan' ELSE 'Unknown' END FROM bridging_sep WHERE no_sep=?", sep);
//                if (statusRawat.equals("Unknown")) {
//                    System.err.println("Status rawat tidak ditemukan untuk SEP: " + sep);
//                    return;
//                }
//
//                // Tentukan kategori INA CBG atau NON INA CBG
//                String kategori = inacbg.equals("INA-CBG") ? "INA-CBG" : "NONINA-CBG";
//
//                // PERBAIKAN: Parse tanggal dengan deteksi format yang benar
//                String year, month, day;
//                
//                System.out.println("Parsing tanggal: '" + tanggal + "'");
//                
//                try {
//                    if (tanggal.matches("\\d{2}-\\d{2}-\\d{4}")) {
//                        // Format DD-MM-YYYY (dari Valid.SetTgl3)
//                        String[] parts = tanggal.split("-");
//                        day = parts[0];    // "07"
//                        month = parts[1];  // "06" 
//                        year = parts[2];   // "2025"
//                        System.out.println("Detected DD-MM-YYYY format: day=" + day + ", month=" + month + ", year=" + year);
//                    } else if (tanggal.matches("\\d{4}-\\d{2}-\\d{2}")) {
//                        // Format YYYY-MM-DD (MySQL format)
//                        String[] parts = tanggal.split("-");
//                        year = parts[0];   // "2025"
//                        month = parts[1];  // "06"
//                        day = parts[2];    // "07"
//                        System.out.println("Detected YYYY-MM-DD format: year=" + year + ", month=" + month + ", day=" + day);
//                    } else {
//                        // Fallback ke current date
//                        LocalDate now = LocalDate.now();
//                        year = String.valueOf(now.getYear());
//                        month = String.format("%02d", now.getMonthValue());
//                        day = String.format("%02d", now.getDayOfMonth());
//                        System.out.println("Using current date fallback: year=" + year + ", month=" + month + ", day=" + day);
//                    }
//                } catch (Exception e) {
//                    System.err.println("Error parsing tanggal: " + e.getMessage());
//                    // Fallback ke current date
//                    LocalDate now = LocalDate.now();
//                    year = String.valueOf(now.getYear());
//                    month = String.format("%02d", now.getMonthValue());
//                    day = String.format("%02d", now.getDayOfMonth());
//                }
//
//                String safeSep = sanitizePath(sep);
//                String safeStatusRawat = sanitizePath(statusRawat);
//
//                // Struktur direktori BARU sesuai permintaan:
//                // tahun/kategori/bulan/tanggal/status/SEP/
//                String currentPath = buildPath(baseUrl, year, kategori, month, day, safeStatusRawat, safeSep);
//
//                System.out.println("Final path structure: " + year + "/" + kategori + "/" + month + "/" + day + "/" + safeStatusRawat + "/" + safeSep + "/");
//                System.out.println("Creating directory structure: " + currentPath);
//
//                // Buat struktur folder satu per satu sesuai hierarki baru
//                createFolder(httpClient, buildPath(baseUrl, year));
//                createFolder(httpClient, buildPath(baseUrl, year, kategori));
//                createFolder(httpClient, buildPath(baseUrl, year, kategori, month));
//                createFolder(httpClient, buildPath(baseUrl, year, kategori, month, day));
//                createFolder(httpClient, buildPath(baseUrl, year, kategori, month, day, safeStatusRawat));
//                createFolder(httpClient, buildPath(baseUrl, year, kategori, month, day, safeStatusRawat, safeSep));
//
//                File fileToUpload = new File(fileName);
//                if (!fileToUpload.exists()) {
//                    System.err.println("File tidak ditemukan: " + fileName);
//                    return;
//                }
//
//                // Sanitize nama file
//                String sanitizedFileName = sanitizeFileName(fileToUpload.getName());
//                String uploadUrl = buildPath(currentPath, sanitizedFileName);
//                uploadFile(httpClient, uploadUrl, fileToUpload, statusRawat, sanitizedFileName);
//
//            }
//
//        } catch (Exception e) {
//            System.err.println("Error upload PDF TTE: " + e.getMessage());
//            e.printStackTrace();
//        }
//    }
//
//    /**
//     * Convert datetime format dari DD-MM-YYYY HH:mm:ss ke YYYY-MM-DD HH:mm:ss untuk MySQL
//     */
//    private String convertToMySQLDateTime(String datetime) {
//        if (datetime == null || datetime.trim().isEmpty()) {
//            return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
//        }
//        
//        try {
//            String trimmed = datetime.trim();
//            System.out.println("Converting datetime: '" + trimmed + "'");
//            
//            // Cek apakah sudah dalam format MySQL (YYYY-MM-DD HH:mm:ss)
//            if (trimmed.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")) {
//                System.out.println("Already in MySQL format: " + trimmed);
//                return trimmed;
//            }
//            
//            // Cek format DD-MM-YYYY HH:mm:ss
//            if (trimmed.matches("\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2}:\\d{2}")) {
//                String[] parts = trimmed.split(" ");
//                String datePart = parts[0]; // DD-MM-YYYY
//                String timePart = parts[1]; // HH:mm:ss
//                
//                String[] dateComponents = datePart.split("-");
//                String day = dateComponents[0];   // DD
//                String month = dateComponents[1]; // MM  
//                String year = dateComponents[2];  // YYYY
//                
//                String mysqlFormat = year + "-" + month + "-" + day + " " + timePart;
//                System.out.println("Converted to MySQL format: " + mysqlFormat);
//                return mysqlFormat;
//            }
//            
//            // Coba format lain yang mungkin: DD/MM/YYYY HH:mm:ss
//            if (trimmed.matches("\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}")) {
//                String[] parts = trimmed.split(" ");
//                String datePart = parts[0]; // DD/MM/YYYY
//                String timePart = parts[1]; // HH:mm:ss
//                
//                String[] dateComponents = datePart.split("/");
//                String day = dateComponents[0];   // DD
//                String month = dateComponents[1]; // MM
//                String year = dateComponents[2];  // YYYY
//                
//                String mysqlFormat = year + "-" + month + "-" + day + " " + timePart;
//                System.out.println("Converted from DD/MM/YYYY format: " + mysqlFormat);
//                return mysqlFormat;
//            }
//            
//            // Jika hanya tanggal tanpa jam (DD-MM-YYYY)
//            if (trimmed.matches("\\d{2}-\\d{2}-\\d{4}")) {
//                String[] dateComponents = trimmed.split("-");
//                String day = dateComponents[0];   // DD
//                String month = dateComponents[1]; // MM
//                String year = dateComponents[2];  // YYYY
//                
//                String mysqlFormat = year + "-" + month + "-" + day + " 00:00:00";
//                System.out.println("Converted date only: " + mysqlFormat);
//                return mysqlFormat;
//            }
//            
//            // Jika tidak cocok format apapun, gunakan current timestamp
//            System.out.println("Unknown format, using current timestamp");
//            return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
//            
//        } catch (Exception e) {
//            System.err.println("Error converting datetime: " + e.getMessage());
//            // Fallback ke current timestamp
//            return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
//        }
//    }
//
//    /**
//     * Build path dengan menghindari double slash
//     */
//    private String buildPath(String... segments) {
//        if (segments == null || segments.length == 0) {
//            return "";
//        }
//        
//        StringBuilder path = new StringBuilder();
//        
//        for (int i = 0; i < segments.length; i++) {
//            String segment = segments[i];
//            if (segment == null || segment.isEmpty()) {
//                continue;
//            }
//            
//            // Hapus slash di awal dan akhir segment
//            segment = segment.replaceAll("^/+", "").replaceAll("/+$", "");
//            
//            if (segment.isEmpty()) {
//                continue;
//            }
//            
//            if (path.length() > 0) {
//                path.append("/");
//            }
//            path.append(segment);
//        }
//        
//        // Pastikan path diakhiri dengan slash jika ini adalah direktori (bukan file)
//        String result = path.toString();
//        
//        // Jika segment terakhir tidak mengandung titik (bukan file), tambahkan trailing slash
//        String lastSegment = segments[segments.length - 1];
//        if (lastSegment != null && !lastSegment.contains(".")) {
//            if (!result.endsWith("/")) {
//                result += "/";
//            }
//        }
//        
//        System.out.println("Built path: " + java.util.Arrays.toString(segments) + " -> " + result);
//        return result;
//    }
//
//    /**
//     * Sanitize path components untuk menghindari karakter ilegal dalam URL
//     */
//    private String sanitizePath(String path) {
//        if (path == null || path.trim().isEmpty()) {
//            return "Unknown";
//        }
//        
//        // Remove atau replace karakter yang bermasalah
//        String sanitized = path.trim()
//                .replaceAll("[\\s]+", "_")        // Spasi jadi underscore
//                .replaceAll("[\\./]", "_")        // Titik dan slash jadi underscore
//                .replaceAll("[^a-zA-Z0-9_-]", "") // Hapus karakter selain alphanumeric, underscore, dash
//                .replaceAll("_{2,}", "_")         // Multiple underscore jadi satu
//                .replaceAll("^_+|_+$", "");       // Hapus underscore di awal/akhir
//        
//        // Jika kosong setelah sanitize, beri default
//        if (sanitized.isEmpty()) {
//            sanitized = "Unknown";
//        }
//        
//        // Maksimal 50 karakter untuk menghindari path terlalu panjang
//        if (sanitized.length() > 50) {
//            sanitized = sanitized.substring(0, 50);
//        }
//        
//        System.out.println("Sanitized path: '" + path + "' -> '" + sanitized + "'");
//        return sanitized;
//    }
//
//    /**
//     * Sanitize nama file
//     */
//    private String sanitizeFileName(String fileName) {
//        if (fileName == null || fileName.trim().isEmpty()) {
//            return "document.pdf";
//        }
//        
//        // Pisahkan nama dan ekstensi
//        String name = fileName;
//        String extension = "";
//        int lastDot = fileName.lastIndexOf('.');
//        if (lastDot > 0) {
//            name = fileName.substring(0, lastDot);
//            extension = fileName.substring(lastDot);
//        }
//        
//        // Sanitize nama file
//        String sanitizedName = name.trim()
//                .replaceAll("[\\s]+", "_")        // Spasi jadi underscore
//                .replaceAll("[^a-zA-Z0-9_-]", "") // Hapus karakter selain alphanumeric, underscore, dash
//                .replaceAll("_{2,}", "_")         // Multiple underscore jadi satu
//                .replaceAll("^_+|_+$", "");       // Hapus underscore di awal/akhir
//        
//        if (sanitizedName.isEmpty()) {
//            sanitizedName = "document";
//        }
//        
//        // Maksimal 100 karakter untuk nama file
//        if (sanitizedName.length() > 100) {
//            sanitizedName = sanitizedName.substring(0, 100);
//        }
//        
//        String result = sanitizedName + extension;
//        System.out.println("Sanitized filename: '" + fileName + "' -> '" + result + "'");
//        return result;
//    }
//
//    private void createFolder(CloseableHttpClient httpClient, String folderUrl) {
//        try {
//            System.out.println("Creating folder: " + folderUrl);
//            
//            // Gunakan URI builder untuk membuat URI yang valid
//            java.net.URI uri;
//            try {
//                uri = new java.net.URI(folderUrl);
//            } catch (java.net.URISyntaxException e) {
//                // Fallback: encode URL secara manual
//                String encodedUrl = encodeUrl(folderUrl);
//                uri = new java.net.URI(encodedUrl);
//            }
//            
//            HttpPut mkcolRequest = new HttpPut(uri) {
//                @Override
//                public String getMethod() {
//                    return "MKCOL";
//                }
//            };
//
//            mkcolRequest.setHeader("Authorization", "Basic "
//                    + Base64.getEncoder().encodeToString((username + ":" + password).getBytes()));
//            mkcolRequest.setHeader("User-Agent", "RSAD-TTE-Client/1.0");
//
//            try ( CloseableHttpResponse response = httpClient.execute(mkcolRequest)) {
//                int status = response.getCode();
//                if (status == 201) {
//                    System.out.println("Folder dibuat: " + folderUrl);
//                } else if (status == 405 || status == 409) {
//                    System.out.println("Folder sudah ada: " + folderUrl + " (Status: " + status + ")");
//                } else {
//                    System.err.println("Gagal buat folder " + folderUrl + " (Status: " + status + ")");
//                    // Print response body untuk debugging
//                    if (response.getEntity() != null) {
//                        String responseBody = new String(response.getEntity().getContent().readAllBytes());
//                        System.err.println("Response: " + responseBody);
//                    }
//                }
//            }
//        } catch (Exception e) {
//            System.err.println("MKCOL error untuk " + folderUrl + ": " + e.getMessage());
//            e.printStackTrace();
//        }
//    }
//
//    private void uploadFile(CloseableHttpClient httpClient, String uploadUrl, File file, String statusRawat, String sanitizedFileName) {
//        try {
//            System.out.println("Uploading file to: " + uploadUrl);
//            
//            // Gunakan URI builder untuk membuat URI yang valid
//            java.net.URI uri;
//            try {
//                uri = new java.net.URI(uploadUrl);
//            } catch (java.net.URISyntaxException e) {
//                // Fallback: encode URL secara manual
//                String encodedUrl = encodeUrl(uploadUrl);
//                uri = new java.net.URI(encodedUrl);
//            }
//            
//            HttpPut uploadRequest = new HttpPut(uri);
//            uploadRequest.setHeader("Authorization", "Basic "
//                    + Base64.getEncoder().encodeToString((username + ":" + password).getBytes()));
//            uploadRequest.setHeader("Content-Type", "application/pdf");
//            uploadRequest.setHeader("User-Agent", "RSAD-TTE-Client/1.0");
//
//            HttpEntity entity = EntityBuilder.create()
//                    .setBinary(Files.readAllBytes(file.toPath()))
//                    .setContentType(ContentType.APPLICATION_PDF)
//                    .build();
//
//            uploadRequest.setEntity(entity);
//
//            try ( CloseableHttpResponse response = httpClient.execute(uploadRequest)) {
//                int statusCode = response.getCode();
//                if (statusCode == 201 || statusCode == 204) {
//                    System.out.println("Upload sukses ke: " + uploadUrl);
//
//                    // Gunakan relative path yang sudah di-sanitize (tanpa base URL)
//                    String urlSaja = uploadUrl.substring(baseUrl.length());
//                    
//                    // Set uploadedPath untuk diakses dari luar class
//                    this.uploadedPath = urlSaja;
//                    
//                    String uploadedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
//
//                    System.out.println("Path relatif (urlSaja): " + urlSaja);
//
//                    Sequel.menyimpantf(
//                            "berkas_tte (no_rawat, no_sep, tanggal, kode, nama_file, file_path, status, kategori, uploaded_at, uploaded_by)",
//                            "?,?,?,?,?,?,?,?,?,?",
//                            "berkas",
//                            10,
//                            new String[]{norawat, sep, tanggaljam, kode, sanitizedFileName, urlSaja, statusRawat, inacbg, uploadedAt, akses.getkode()}
//                    );
//
//                } else {
//                    System.err.println("Upload gagal (Status: " + statusCode + ")");
//                    // Print response body untuk debugging
//                    if (response.getEntity() != null) {
//                        String responseBody = new String(response.getEntity().getContent().readAllBytes());
//                        System.err.println("Response: " + responseBody);
//                    }
//                }
//            }
//        } catch (Exception e) {
//            System.err.println("Upload error: " + e.getMessage());
//            e.printStackTrace();
//        }
//    }
//    
//    /**
//     * Encode URL path dengan benar untuk menghindari karakter ilegal
//     */
//    private String encodeUrl(String url) {
//        try {
//            if (url == null || url.trim().isEmpty()) {
//                return url;
//            }
//            
//            // Normalize slash terlebih dahulu
//            url = url.replaceAll("/+", "/");
//            
//            // Split URL menjadi base dan path
//            String[] parts = url.split("://", 2);
//            if (parts.length != 2) {
//                return url; // Kembalikan original jika format tidak sesuai
//            }
//            
//            String protocol = parts[0];
//            String remaining = parts[1];
//            
//            // Split menjadi host dan path
//            int firstSlash = remaining.indexOf('/');
//            if (firstSlash == -1) {
//                return url; // Tidak ada path untuk di-encode
//            }
//            
//            String hostPart = remaining.substring(0, firstSlash);
//            String pathPart = remaining.substring(firstSlash);
//            
//            // Normalize path - hapus multiple slash
//            pathPart = pathPart.replaceAll("/+", "/");
//            
//            // Encode setiap segment path
//            String[] pathSegments = pathPart.split("/");
//            StringBuilder encodedPath = new StringBuilder();
//            
//            for (String segment : pathSegments) {
//                if (!segment.isEmpty()) {
//                    encodedPath.append("/").append(URLEncoder.encode(segment, StandardCharsets.UTF_8));
//                }
//            }
//            
//            // Jika path asli diakhiri dengan slash, pertahankan
//            if (pathPart.endsWith("/") && !encodedPath.toString().endsWith("/")) {
//                encodedPath.append("/");
//            }
//            
//            // Reconstruct URL
//            String result = protocol + "://" + hostPart + encodedPath.toString();
//            
//            // Fix over-encoding untuk karakter yang aman
//            result = result.replace("%2D", "-");  // Dash tidak perlu di-encode
//            result = result.replace("%5F", "_");  // Underscore tidak perlu di-encode
//            
//            System.out.println("Encoded URL: " + url + " -> " + result);
//            return result;
//            
//        } catch (Exception e) {
//            System.err.println("Error encoding URL: " + e.getMessage());
//            return url; // Return original jika ada error
//        }
//    }
//    
//    // Method untuk mengambil path yang sudah diupload
//    public String getUploadedPath() {
//        return uploadedPath;
//    }
//    
//    // ===== METHOD TAMBAHAN UNTUK PENGELOLAAN FILE TTE =====
//    
//    /**
//     * Insert status TTE ke database untuk audit trail
//     */
//    public void insertStatusTTE(String noRawat, String nik, String tanggal, String namaBerkas,
//            String statusCode, String lokasiFile, String status) {
//        if (koneksi == null) {
//            System.err.println("Warning: No database connection provided for insertStatusTTE");
//            return;
//        }
//        
//        try {
//            String sql = "INSERT INTO status_tte (no_rawat, nik, tanggal, nama_berkas, status_code, lokasi_file, status) VALUES (?,?,?,?,?,?,?)";
//            try (PreparedStatement pst = koneksi.prepareStatement(sql)) {
//                pst.setString(1, noRawat);
//                pst.setString(2, nik);
//                pst.setString(3, tanggal);
//                pst.setString(4, namaBerkas);
//                pst.setString(5, statusCode);
//                pst.setString(6, lokasiFile);
//                pst.setString(7, status);
//                pst.executeUpdate();
//                System.out.println("Status TTE saved: " + status);
//            }
//        } catch (SQLException ex) {
//            System.out.println("Failed to save TTE status: " + ex.getMessage());
//            ex.printStackTrace();
//        }
//    }
//
//    /**
//     * Buka dokumen yang sudah ada (NextCloud atau lokal)
//     */
//    public void openExistingDocument(String filePath, String namaFile) {
//        try {
//            System.out.println("Opening existing document: " + filePath);
//
//            // Cek apakah file path adalah NextCloud path atau local path
//            if (filePath.contains("/") && !filePath.startsWith("C:") && !filePath.startsWith("/") && !filePath.startsWith("\\")) {
//                // Kemungkinan NextCloud path (relative path)
//                System.out.println("Detected NextCloud path, opening with PDF viewer");
//
//                // Cek apakah bisa diakses sebagai NextCloud path
//                try {
//                    openPDFFromNextCloud(filePath);
//                    return;
//                } catch (Exception e) {
//                    System.out.println("Failed to open from NextCloud: " + e.getMessage());
//                    // Fallback ke local file jika gagal
//                }
//            }
//
//            // Coba buka sebagai file lokal
//            File localFile = new File(filePath);
//            if (localFile.exists()) {
//                System.out.println("Opening local file: " + localFile.getAbsolutePath());
//                Desktop.getDesktop().browse(localFile.toURI());
//            } else {
//                // File tidak ditemukan, coba berbagai kemungkinan
//                System.out.println("File not found at: " + filePath);
//
//                // Coba cari di direktori aplikasi
//                String[] possiblePaths = {
//                    filePath,
//                    "./" + namaFile,
//                    "./report/" + namaFile,
//                    "./" + filePath,
//                    System.getProperty("user.dir") + "/" + namaFile
//                };
//
//                boolean fileFound = false;
//                for (String path : possiblePaths) {
//                    File testFile = new File(path);
//                    if (testFile.exists()) {
//                        System.out.println("Found file at alternative path: " + path);
//                        Desktop.getDesktop().browse(testFile.toURI());
//                        fileFound = true;
//                        break;
//                    }
//                }
//
//                if (!fileFound) {
//                    // Terakhir, coba sebagai NextCloud path
//                    try {
//                        System.out.println("Trying as NextCloud path: " + filePath);
//                        openPDFFromNextCloud(filePath);
//                    } catch (Exception e) {
//                        // Semua gagal
//                        JOptionPane.showMessageDialog(null,
//                                "File tidak ditemukan di semua lokasi yang dicoba:\n"
//                                + "Path: " + filePath + "\n"
//                                + "File: " + namaFile + "\n\n"
//                                + "File mungkin sudah dipindah atau dihapus.",
//                                "File Tidak Ditemukan",
//                                JOptionPane.ERROR_MESSAGE
//                        );
//                    }
//                }
//            }
//
//        } catch (Exception e) {
//            System.out.println("Error opening existing document: " + e.getMessage());
//            e.printStackTrace();
//
//            JOptionPane.showMessageDialog(null,
//                    "Gagal membuka dokumen: " + e.getMessage() + "\n"
//                    + "File: " + namaFile + "\n"
//                    + "Path: " + filePath,
//                    "Error",
//                    JOptionPane.ERROR_MESSAGE
//            );
//        }
//    }
//
//    /**
//     * Buka PDF dari NextCloud menggunakan ViewPDFNextcloud
//     */
//    public void openPDFFromNextCloud(String relativePath) {
//        try {
//            System.out.println("Opening PDF from NextCloud: " + relativePath);
//
//            // Buat frame baru untuk menampilkan PDF
//            JFrame pdfFrame = new JFrame("PDF Viewer - " + relativePath);
//            pdfFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
//            pdfFrame.setSize(1000, 700);
//            pdfFrame.setLocationRelativeTo(null);
//
//            // Buat viewer panel menggunakan ViewPDFNextcloud
//            ViewPDFNextcloud pdfViewer = new ViewPDFNextcloud();
//            JPanel viewerPanel = pdfViewer.getViewerPanel(relativePath);
//
//            if (viewerPanel != null) {
//                pdfFrame.add(viewerPanel);
//                pdfFrame.setVisible(true);
//                System.out.println("PDF viewer opened successfully");
//            } else {
//                // Fallback jika viewer gagal
//                JOptionPane.showMessageDialog(null,
//                        "Gagal membuka PDF viewer. Coba buka manual di NextCloud.",
//                        "Error",
//                        JOptionPane.ERROR_MESSAGE);
//            }
//
//        } catch (Exception e) {
//            System.out.println("Error opening PDF from NextCloud: " + e.getMessage());
//            e.printStackTrace();
//
//            // Show error dialog dengan opsi alternatif
//            int retry = JOptionPane.showConfirmDialog(
//                    null,
//                    "Gagal membuka PDF dari NextCloud: " + e.getMessage() + "\n\n"
//                    + "Apakah Anda ingin mencoba membuka URL NextCloud di browser?",
//                    "Error PDF Viewer",
//                    JOptionPane.YES_NO_OPTION,
//                    JOptionPane.ERROR_MESSAGE
//            );
//
//            if (retry == JOptionPane.YES_OPTION) {
//                try {
//                    String nextcloudUrl = koneksiDB.URLNEXTCLOUD() + koneksiDB.USERNEXTCLOUD() + "/" + relativePath;
//                    Desktop.getDesktop().browse(java.net.URI.create(nextcloudUrl));
//                } catch (Exception ex) {
//                    JOptionPane.showMessageDialog(null,
//                            "Gagal membuka browser: " + ex.getMessage(),
//                            "Error",
//                            JOptionPane.ERROR_MESSAGE);
//                }
//            }
//        }
//    }
//    
//    /**
//     * Buka PDF dari NextCloud dalam form embedded (Modal Dialog)
//     */
//    public void openPDFFromNextCloudInForm(String relativePath, String fileName, Component parentComponent) {
//        try {
//            System.out.println("Opening PDF from NextCloud in embedded viewer: " + relativePath);
//            
//            // Buat viewer panel menggunakan ViewPDFNextcloud
//            ViewPDFNextcloud pdfViewer = new ViewPDFNextcloud();
//            JPanel viewerPanel = pdfViewer.getViewerPanel(relativePath);
//            
//            if (viewerPanel != null) {
//                // Embed viewer dalam dialog modal
//                showPDFInDialog(viewerPanel, "PDF Viewer - " + fileName + " (NextCloud)", parentComponent);
//                System.out.println("PDF viewer embedded successfully");
//            } else {
//                throw new Exception("Failed to create PDF viewer panel");
//            }
//            
//        } catch (Exception e) {
//            System.out.println("Error opening PDF from NextCloud in form: " + e.getMessage());
//            e.printStackTrace();
//            
//            // Fallback ke external viewer
//            JOptionPane.showMessageDialog(parentComponent,
//                "Gagal membuka PDF dalam form. Membuka dengan viewer eksternal...",
//                "Warning",
//                JOptionPane.WARNING_MESSAGE
//            );
//            openPDFFromNextCloud(relativePath);
//        }
//    }
//    
//    /**
//     * Buka PDF lokal dalam form embedded (Modal Dialog)
//     */
//    public void openLocalPDFInForm(File pdfFile, String fileName, Component parentComponent) {
//        try {
//            System.out.println("Opening local PDF in embedded viewer: " + pdfFile.getAbsolutePath());
//            
//            // Buat viewer panel untuk file lokal menggunakan ICEpdf
//            JPanel viewerPanel = createLocalPDFViewer(pdfFile);
//            
//            if (viewerPanel != null) {
//                // Embed viewer dalam dialog modal
//                showPDFInDialog(viewerPanel, "PDF Viewer - " + fileName + " (Local)", parentComponent);
//                System.out.println("Local PDF viewer embedded successfully");
//            } else {
//                throw new Exception("Failed to create local PDF viewer panel");
//            }
//            
//        } catch (Exception e) {
//            System.out.println("Error opening local PDF in form: " + e.getMessage());
//            e.printStackTrace();
//            
//            // Fallback ke external viewer
//            try {
//                Desktop.getDesktop().browse(pdfFile.toURI());
//            } catch (Exception ex) {
//                JOptionPane.showMessageDialog(parentComponent,
//                    "Gagal membuka PDF: " + ex.getMessage(),
//                    "Error",
//                    JOptionPane.ERROR_MESSAGE
//                );
//            }
//        }
//    }
//    
//    /**
//     * Buat viewer panel untuk file PDF lokal menggunakan ICEpdf
//     */
//    private JPanel createLocalPDFViewer(File pdfFile) {
//        try {
//            // Import ICEpdf classes
//            org.icepdf.ri.common.SwingController controller = new org.icepdf.ri.common.SwingController();
//            org.icepdf.ri.common.SwingViewBuilder factory = new org.icepdf.ri.common.SwingViewBuilder(controller);
//            
//            JPanel viewerComponentPanel = factory.buildViewerPanel();
//            
//            // Buka dokumen dari file lokal
//            controller.openDocument(pdfFile.getAbsolutePath());
//            
//            return viewerComponentPanel;
//            
//        } catch (Exception e) {
//            System.out.println("Error creating local PDF viewer: " + e.getMessage());
//            return null;
//        }
//    }
//    
//    /**
//     * Tampilkan PDF dalam dialog modal
//     */
//    private void showPDFInDialog(JPanel viewerPanel, String title, Component parentComponent) {
//        try {
//            // Buat dialog modal
//            Window parentWindow = SwingUtilities.getWindowAncestor(parentComponent);
//            JDialog pdfDialog;
//            
//            if (parentWindow instanceof Frame) {
//                pdfDialog = new JDialog((Frame) parentWindow, title, true);
//            } else if (parentWindow instanceof Dialog) {
//                pdfDialog = new JDialog((Dialog) parentWindow, title, true);
//            } else {
//                pdfDialog = new JDialog((Frame) null, title, true);
//            }
//            
//            pdfDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
//            pdfDialog.setSize(1000, 700);
//            pdfDialog.setLocationRelativeTo(parentComponent);
//            
//            // Tambahkan toolbar sederhana
//            JPanel toolbarPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
//            JButton closeButton = new JButton("Tutup");
//            closeButton.addActionListener(e -> pdfDialog.dispose());
//            
//            JLabel titleLabel = new JLabel(title);
//            titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD));
//            
//            toolbarPanel.add(titleLabel);
//            toolbarPanel.add(Box.createHorizontalGlue());
//            toolbarPanel.add(closeButton);
//            
//            // Layout dialog
//            pdfDialog.setLayout(new BorderLayout());
//            pdfDialog.add(toolbarPanel, BorderLayout.NORTH);
//            pdfDialog.add(viewerPanel, BorderLayout.CENTER);
//            
//            // Tampilkan dialog
//            pdfDialog.setVisible(true);
//            
//        } catch (Exception e) {
//            System.out.println("Error showing PDF in dialog: " + e.getMessage());
//            e.printStackTrace();
//        }
//    }
//}