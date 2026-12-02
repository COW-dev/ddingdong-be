package ddingdong.ddingdongBE.analytics.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AnalyticsEventName {
    FORM_SUBMITTED("form_submitted"),
    APPLICANT_RESULT_SET("applicant_result_set"),
    FORM_CREATED("form_created");

    private final String value;
}
