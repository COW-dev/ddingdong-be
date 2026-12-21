package ddingdong.ddingdongBE.common.utils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public class TimeUtils {

    private static final String DATE_FORMAT = "yyyy-MM-dd HH:mm";

    public static LocalDateTime parseToLocalDateTime(String dateString) {
        if (dateString == null || dateString.isBlank()) {
            return null;
        }

        try {
            return LocalDateTime.parse(dateString, DateTimeFormatter.ofPattern(DATE_FORMAT));
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("날짜는 " + DATE_FORMAT + " 형식이어야 합니다.", exception);
        }
    }

    public static LocalDateTime processDate(String dateString, LocalDateTime currentDate) {
        if (dateString == null) {
            return null;
        }

        if (dateString.isBlank()) {
            return null;
        }

        return parseToLocalDateTime(dateString);
    }

    public static String getYearAndMonth(LocalDate date) {
        return date.getYear() + "-" + date.getMonthValue();
    }
}
