package ddingdong.ddingdongBE.analytics.service.event;

import ddingdong.ddingdongBE.analytics.entity.AnalyticsEventName;
import ddingdong.ddingdongBE.analytics.service.dto.DeviceIdentity;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 스레드 사이를 이동하는 불변 이벤트. 팩토리 메서드가 이벤트별 허용 속성만 담는다.
 */
public record AnalyticsEvent(
        UUID id,
        AnalyticsEventName eventName,
        String userId,
        String deviceId,
        Map<String, Object> properties,
        Instant occurredAt
) {

    private static final String FORM_ID = "form_id";
    private static final String CLUB_ID = "club_id";
    private static final String DEVICE_ID_SOURCE = "device_id_source";
    private static final String STATUS = "status";
    private static final String CHANGED_COUNT = "changed_count";
    private static final String CLUB_USER_ID_PREFIX = "club-";

    public AnalyticsEvent {
        properties = Map.copyOf(properties);
    }

    // 동아리가 없는 폼은 club_id 없이 기록한다.
    public static AnalyticsEvent formSubmitted(Long formId, Long clubId, DeviceIdentity deviceIdentity) {
        Map<String, Object> properties = new HashMap<>();
        properties.put(FORM_ID, formId);
        properties.put(DEVICE_ID_SOURCE, deviceIdentity.source().getValue());
        if (clubId != null) {
            properties.put(CLUB_ID, clubId);
        }
        return create(AnalyticsEventName.FORM_SUBMITTED, null, deviceIdentity.deviceId(), properties);
    }

    public static AnalyticsEvent applicantResultSet(Long clubId, Long formId, FormApplicationStatus status,
                                                    long changedCount) {
        return create(AnalyticsEventName.APPLICANT_RESULT_SET, toUserId(clubId), null,
                Map.of(FORM_ID, formId, STATUS, status.name(), CHANGED_COUNT, changedCount));
    }

    public static AnalyticsEvent formCreated(Long clubId, Long formId) {
        return create(AnalyticsEventName.FORM_CREATED, toUserId(clubId), null, Map.of(FORM_ID, formId));
    }

    private static AnalyticsEvent create(AnalyticsEventName eventName, String userId, String deviceId,
                                         Map<String, Object> properties) {
        return new AnalyticsEvent(UUID.randomUUID(), eventName, userId, deviceId, properties,
                Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }

    private static String toUserId(Long clubId) {
        return CLUB_USER_ID_PREFIX + clubId;
    }
}
