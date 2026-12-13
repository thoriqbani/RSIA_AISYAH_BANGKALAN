package fungsi;

public class LogSatuSehat {

    private static final int MAX_AKSI_LEN = 30;

    public static void checkTable() {
        // Tabel log_satusehat sudah tersedia di database.
    }

    public static void catat(String noRawat, String jenisResource, String aksi,
            String requestJson, String responseId, String responseMessage,
            String status, String errorException) {
        try {
            sekuel Sequel = new sekuel();
            int percobaan = 1;
            try {
                String jml = Sequel.cariIsi(
                        "select count(*) from log_satusehat where no_rawat=? and jenis_resource=?",
                        noRawat, jenisResource);
                if (jml != null && !jml.equals("")) {
                    percobaan = Integer.parseInt(jml) + 1;
                }
            } catch (Exception e) {
                percobaan = 1;
            }

            String safeAksi = (aksi == null) ? "" : aksi;
            if (safeAksi.length() > MAX_AKSI_LEN) {
                safeAksi = safeAksi.substring(0, MAX_AKSI_LEN);
            }
            String safeStatus = (status == null) ? "" : status;
            if (safeStatus.length() > 20) {
                safeStatus = safeStatus.substring(0, 20);
            }
            String safeUser = akses.getnamauser();
            if (safeUser == null) safeUser = "";
            if (safeUser.length() > 50) {
                safeUser = safeUser.substring(0, 50);
            }
            String safeResource = (jenisResource == null) ? "" : jenisResource;
            if (safeResource.length() > 60) {
                safeResource = safeResource.substring(0, 60);
            }

            Sequel.queryu2tf("insert into log_satusehat "
                    + "(no_rawat,jenis_resource,aksi,request_json,response_id,response_message,status,error_exception,percobaan_ke,tanggal,user) "
                    + "values (?,?,?,?,?,?,?,?,?,now(),?)", 10, new String[]{
                        noRawat,
                        safeResource,
                        safeAksi,
                        requestJson == null ? "" : requestJson,
                        responseId == null ? "" : responseId,
                        responseMessage == null ? "" : responseMessage,
                        safeStatus,
                        errorException == null ? "" : errorException,
                        String.valueOf(percobaan),
                        safeUser
                    });
        } catch (Exception e) {
            System.out.println("Log SatuSehat gagal dicatat : " + e);
        }
    }
}
