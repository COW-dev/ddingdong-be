package ddingdong.ddingdongBE.common.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TimeUtilsTest {

    @DisplayName("yyyy-MM-dd HH:mm 형식의 문자열은 날짜로 변환된다.")
    @Test
    void parseValidDate() {
        assertThat(TimeUtils.parseToLocalDateTime("2026-09-14 18:30"))
                .isEqualTo(LocalDateTime.of(2026, 9, 14, 18, 30));
    }

    @DisplayName("형식에 맞지 않거나 존재하지 않는 시각은 잘못된 입력으로 처리된다.")
    @ParameterizedTest
    @ValueSource(strings = {"2026-09-14", "2026-09-14T18:30", "2026-09-14 25:00", "날짜"})
    void rejectInvalidDate(String invalidDate) {
        assertThatThrownBy(() -> TimeUtils.parseToLocalDateTime(invalidDate))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("날짜는 yyyy-MM-dd HH:mm 형식이어야 합니다.");
    }
}
