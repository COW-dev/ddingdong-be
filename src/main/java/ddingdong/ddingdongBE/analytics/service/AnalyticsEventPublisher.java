package ddingdong.ddingdongBE.analytics.service;

import ddingdong.ddingdongBE.analytics.entity.AnalyticsEventName;
import ddingdong.ddingdongBE.analytics.service.dto.DeviceIdentity;
import ddingdong.ddingdongBE.analytics.service.event.AnalyticsEvent;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 업무 트랜잭션 안에서 이벤트를 준비한다. 준비 실패가 업무로 전파되지 않게 여기서 처리한다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyticsEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    public void publishFormSubmitted(Long formId, Long clubId, DeviceIdentity deviceIdentity) {
        publish(AnalyticsEventName.FORM_SUBMITTED,
                () -> AnalyticsEvent.formSubmitted(formId, clubId, deviceIdentity));
    }

    public void publishApplicantResultSet(Long clubId, Long formId, FormApplicationStatus status, long changedCount) {
        if (clubId == null) {
            return;
        }
        publish(AnalyticsEventName.APPLICANT_RESULT_SET,
                () -> AnalyticsEvent.applicantResultSet(clubId, formId, status, changedCount));
    }

    public void publishFormCreated(Long clubId, Long formId) {
        publish(AnalyticsEventName.FORM_CREATED, () -> AnalyticsEvent.formCreated(clubId, formId));
    }

    private void publish(AnalyticsEventName eventName, Supplier<AnalyticsEvent> eventSupplier) {
        try {
            applicationEventPublisher.publishEvent(eventSupplier.get());
        } catch (RuntimeException exception) {
            log.error("분석 이벤트 처리 실패 : stage=PREPARE, event={}, code=EVENT_PREPARE_FAILED",
                    eventName.getValue());
        }
    }
}
