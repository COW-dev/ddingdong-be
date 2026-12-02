package ddingdong.ddingdongBE.common.exception;

import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

public class AnalyticsException extends CustomException {

    public AnalyticsException(String message, int errorCode) {
        super(message, errorCode);
    }

    public static final class AnalyticsSerializationException extends AnalyticsException {

        private static final String MESSAGE = "분석 이벤트 직렬화에 실패했습니다.";

        public AnalyticsSerializationException() {
            super(MESSAGE, INTERNAL_SERVER_ERROR.value());
        }
    }
}
