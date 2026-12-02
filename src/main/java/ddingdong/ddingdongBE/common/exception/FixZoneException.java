package ddingdong.ddingdongBE.common.exception;

import static org.springframework.http.HttpStatus.FORBIDDEN;

public class FixZoneException extends CustomException {

    public FixZoneException(String message, int errorCode) {
        super(message, errorCode);
    }

    public static final class FixZoneAccessDeniedException extends FixZoneException {

        private static final String MESSAGE = "픽스존에 접근할 권한이 없습니다.";

        public FixZoneAccessDeniedException() {
            super(MESSAGE, FORBIDDEN.value());
        }
    }
}
