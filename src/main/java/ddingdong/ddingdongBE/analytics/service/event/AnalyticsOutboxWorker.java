package ddingdong.ddingdongBE.analytics.service.event;

import ddingdong.ddingdongBE.analytics.service.AnalyticsOutboxService;
import ddingdong.ddingdongBE.common.exception.AnalyticsException.AnalyticsSerializationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 트랜잭션 밖에서 저장을 호출해 커밋 실패까지 처리한다. 값이 로그에 남지 않도록 원본 예외는 출력하지 않는다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyticsOutboxWorker {

    private final AnalyticsOutboxService analyticsOutboxService;

    public void record(AnalyticsEvent event) {
        try {
            analyticsOutboxService.create(event);
        } catch (AnalyticsSerializationException exception) {
            log.error("분석 이벤트 처리 실패 : stage=RECORD, event={}, code=SERIALIZATION_FAILED",
                    event.eventName().getValue());
        } catch (RuntimeException exception) {
            log.error("분석 이벤트 처리 실패 : stage=RECORD, event={}, code=OUTBOX_WRITE_FAILED",
                    event.eventName().getValue());
        }
    }
}
