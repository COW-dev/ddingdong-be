package ddingdong.ddingdongBE.analytics.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ddingdong.ddingdongBE.analytics.entity.AnalyticsOutbox;
import ddingdong.ddingdongBE.analytics.repository.AnalyticsOutboxRepository;
import ddingdong.ddingdongBE.analytics.service.event.AnalyticsEvent;
import ddingdong.ddingdongBE.common.exception.AnalyticsException.AnalyticsSerializationException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GeneralAnalyticsOutboxService implements AnalyticsOutboxService {

    private final AnalyticsOutboxRepository analyticsOutboxRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void create(AnalyticsEvent event) {
        analyticsOutboxRepository.save(AnalyticsOutbox.createPending(
                event.id(),
                event.eventName(),
                event.userId(),
                event.deviceId(),
                serialize(event.properties()),
                event.occurredAt()));
    }

    private String serialize(Map<String, Object> properties) {
        try {
            return objectMapper.writeValueAsString(properties);
        } catch (JsonProcessingException exception) {
            throw new AnalyticsSerializationException();
        }
    }
}
