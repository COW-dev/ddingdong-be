package ddingdong.ddingdongBE.common.exception;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.METHOD_NOT_ALLOWED;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE;
import static org.springframework.http.HttpStatus.UNSUPPORTED_MEDIA_TYPE;

import io.sentry.Sentry;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import jakarta.validation.ConstraintViolationException;
import java.util.NoSuchElementException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Hidden
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class CustomExceptionHandler {

    @ResponseStatus(INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Throwable.class)
    public ErrorResponse handleSystemException(Throwable exception, HttpServletRequest request) {
        String connectionInfo = createLogConnectionInfo(request);

        String requestMethod = request.getMethod();
        String requestUrl = request.getRequestURI();
        String queryString =
            (request.getQueryString() != null) ? "?" + request.getQueryString() : "";
        String clientIp =
            (request.getHeader("X-Forwarded-For") != null) ? request.getHeader("X-Forwarded-For")
                : request.getRemoteAddr();

        loggingApplicationError(connectionInfo
                + "\n"
                + "[SYSTEM-ERROR]" + " : " + exception.getMessage(), exception);

        Sentry.captureException(exception, scope -> {
            scope.setExtra("requestMethod", requestMethod);
            scope.setExtra("requestUrl", requestUrl);
            scope.setExtra("queryString", queryString);
            scope.setExtra("clientIp", clientIp);

            String requestBody = getRequestBody(request);
            if (requestBody != null) {
                scope.setExtra("requestBody", requestBody);
            }
        });

        return new ErrorResponse(INTERNAL_SERVER_ERROR.value(), "Internal Sever Error", LocalDateTime.now());
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(IllegalArgumentException.class)
    public ErrorResponse handleIllegalArgumentException(IllegalArgumentException exception,
                                                        HttpServletRequest request) {
        String connectionInfo = createLogConnectionInfo(request);

        loggingApplicationWarn(connectionInfo
                + "\n"
                + exception.getClass().getSimpleName() + " : " + exception.getMessage(), exception);

        return new ErrorResponse(BAD_REQUEST.value(), exception.getMessage(), LocalDateTime.now()
        );
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ErrorResponse> handlePersistenceException(CustomException exception, HttpServletRequest request) {
        String connectionInfo = createLogConnectionInfo(request);

        loggingApplicationWarn(connectionInfo
                + "\n"
                + exception.getErrorCode() + " : " + exception.getMessage(), exception);

        return ResponseEntity.status(exception.getErrorCode())
                .body(new ErrorResponse(exception.getErrorCode(), exception.getMessage(), LocalDateTime.now()));
    }

    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ExceptionHandler(AuthenticationException.class)
    public ErrorResponse handleAuthenticationException(AuthenticationException exception, HttpServletRequest request) {
        String connectionInfo = createLogConnectionInfo(request);

        loggingApplicationWarn(connectionInfo
                + "\n"
                + exception.getClass().getSimpleName() + " : " + exception.getMessage(), exception);

        return new ErrorResponse(exception.getErrorCode(), exception.getMessage(), LocalDateTime.now()
        );
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ErrorResponse handleMethodArgumentNotValidException(MethodArgumentNotValidException exception,
                                                               HttpServletRequest request) {
        String connectionInfo = createLogConnectionInfo(request);

        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("입력된 값이 올바르지 않습니다.");

        loggingApplicationWarn(connectionInfo
                + "\n"
                + exception.getClass().getSimpleName() + " : " + message, exception);

        return new ErrorResponse(BAD_REQUEST.value(), message, LocalDateTime.now()
        );
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(ConstraintViolationException.class)
    public ErrorResponse handleConstraintViolationException(ConstraintViolationException exception,
                                                            HttpServletRequest request) {
        String connectionInfo = createLogConnectionInfo(request);

        String message = exception.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getMessage())
                .orElse("입력된 값이 올바르지 않습니다.");

        loggingApplicationWarn(connectionInfo
                + "\n"
                + exception.getClass().getSimpleName() + " : " + message, exception);

        return new ErrorResponse(BAD_REQUEST.value(), message, LocalDateTime.now());
    }

    // TODO : NoSuchElementException 대신 PersistenceException.ResourceNotFound()로 전환 필요
    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(BAD_REQUEST)
    public ExceptionResponse handleNoSuchElementException(NoSuchElementException e) {
        return ExceptionResponse.of(BAD_REQUEST, e.getMessage());
    }

    // TODO : presigned url 도입 시, 삭제 예정
    @ExceptionHandler(MissingServletRequestPartException.class)
    @ResponseStatus(NOT_FOUND)
    public ExceptionResponse handleMissingServletRequestPartException(MissingServletRequestPartException e) {
        return ExceptionResponse.of(BAD_REQUEST, e.getMessage());
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ErrorResponse handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(BAD_REQUEST, "요청 값의 형식이 올바르지 않습니다: " + exception.getName(), exception, request);
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ErrorResponse handleMissingServletRequestParameterException(MissingServletRequestParameterException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(BAD_REQUEST, "필수 파라미터가 누락되었습니다: " + exception.getParameterName(), exception, request);
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ErrorResponse handleMissingRequestHeaderException(MissingRequestHeaderException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(BAD_REQUEST, "필수 헤더가 누락되었습니다: " + exception.getHeaderName(), exception, request);
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ErrorResponse handleHttpMessageNotReadableException(HttpMessageNotReadableException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(BAD_REQUEST, "요청 본문이 없거나 형식이 올바르지 않습니다.", exception, request);
    }

    @ResponseStatus(NOT_FOUND)
    @ExceptionHandler(NoResourceFoundException.class)
    public ErrorResponse handleNoResourceFoundException(NoResourceFoundException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(NOT_FOUND, "존재하지 않는 경로입니다.", exception, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        return ResponseEntity.status(METHOD_NOT_ALLOWED)
                .headers(exception.getHeaders())
                .body(createClientErrorResponse(METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다.", exception, request));
    }

    @ResponseStatus(UNSUPPORTED_MEDIA_TYPE)
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ErrorResponse handleHttpMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 Content-Type입니다.", exception, request);
    }

    @ResponseStatus(PAYLOAD_TOO_LARGE)
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ErrorResponse handleMaxUploadSizeExceededException(MaxUploadSizeExceededException exception,
                                     HttpServletRequest request) {
        return createClientErrorResponse(PAYLOAD_TOO_LARGE, "업로드 가능한 파일 크기를 초과했습니다.", exception, request);
    }

    private ErrorResponse createClientErrorResponse(HttpStatus status, String message, Exception exception,
                                                    HttpServletRequest request) {
        loggingApplicationWarn(createLogConnectionInfo(request)
                + "\n"
                + exception.getClass().getSimpleName() + " : " + exception.getMessage(), exception);

        return new ErrorResponse(status.value(), message, LocalDateTime.now());
    }

    private String createLogConnectionInfo(HttpServletRequest request) {
        String requestMethod = request.getMethod();
        String requestUrl = request.getRequestURI();
        String queryString = request.getQueryString();
        String clientIp = request.getHeader("X-Forwarded-For") != null ? request.getHeader("X-Forwarded-For")
                : request.getRemoteAddr();

        return requestMethod + requestUrl + "?" + queryString + " from ip: " + clientIp;
    }

    private void loggingApplicationWarn(String applicationLog, Throwable e) {
        log.warn("errorLog = {}", applicationLog, e);
    }

    private void loggingApplicationError(String applicationLog, Throwable e) {
        log.error("errorLog = {}", applicationLog, e);
    }

    private String getRequestBody(HttpServletRequest request) {
        try (
            InputStream inputStream = request.getInputStream();
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))
        ) {
            StringBuilder stringBuilder = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                stringBuilder.append(line);
            }

            return stringBuilder.toString();
        } catch (Exception e) {
            return null;
        }

    }
}
