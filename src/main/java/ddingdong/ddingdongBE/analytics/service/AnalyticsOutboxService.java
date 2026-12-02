package ddingdong.ddingdongBE.analytics.service;

import ddingdong.ddingdongBE.analytics.service.event.AnalyticsEvent;

public interface AnalyticsOutboxService {

    void create(AnalyticsEvent event);
}
