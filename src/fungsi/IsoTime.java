package fungsi;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Helper konversi tanggal/waktu lokal (Asia/Jakarta +07:00) ke format ISO-8601 UTC.
 */
public final class IsoTime {

    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    private static final DateTimeFormatter UTC_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'+00:00'");
    private static final DateTimeFormatter[] LOCAL_DT_FORMATS = new DateTimeFormatter[]{
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME
    };

    private IsoTime() {
    }

    /**
     * Mengubah string tanggal/waktu ke format ISO-8601 UTC (yyyy-MM-dd'T'HH:mm:ss+00:00).
     * Mengembalikan string kosong bila input kosong atau tidak valid.
     */
    public static String toUtc(String value) {
        if (value == null) {
            return "";
        }
        String raw = value.trim();
        if (raw.isEmpty() || "null".equalsIgnoreCase(raw)) {
            return "";
        }
        try {
            OffsetDateTime odt = OffsetDateTime.parse(raw);
            return odt.withOffsetSameInstant(ZoneOffset.UTC).format(UTC_FMT);
        } catch (Exception ignored) {
        }
        for (DateTimeFormatter fmt : LOCAL_DT_FORMATS) {
            try {
                LocalDateTime ldt = LocalDateTime.parse(raw, fmt);
                return ldt.atZone(WIB).withZoneSameInstant(ZoneOffset.UTC).format(UTC_FMT);
            } catch (Exception ignored) {
            }
        }
        try {
            LocalDate ld = LocalDate.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE);
            return ld.atStartOfDay(WIB).withZoneSameInstant(ZoneOffset.UTC).format(UTC_FMT);
        } catch (Exception ignored) {
        }
        return "";
    }
}
