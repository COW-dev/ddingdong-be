package ddingdong.ddingdongBE.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ddingdong.ddingdongBE.analytics.repository.AnalyticsOutboxRepository;
import ddingdong.ddingdongBE.analytics.service.AnalyticsActorResolver;
import ddingdong.ddingdongBE.analytics.service.AnalyticsEventPublisher;
import ddingdong.ddingdongBE.analytics.service.GeneralAnalyticsOutboxService;
import ddingdong.ddingdongBE.analytics.service.event.AnalyticsEvent;
import ddingdong.ddingdongBE.analytics.service.event.AnalyticsOutboxWorker;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(OutputCaptureExtension.class)
class AnalyticsOutboxServiceUnitTest {

    @DisplayName("직렬화에 실패하면 저장하지 않고 고정 코드만 로그에 남긴다.")
    @Test
    void isolateSerializationFailure(CapturedOutput output) throws JsonProcessingException {
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        AnalyticsOutboxRepository repository = mock(AnalyticsOutboxRepository.class);
        given(objectMapper.writeValueAsString(any())).willThrow(new JsonProcessingException("비밀값") {
        });
        AnalyticsOutboxWorker worker = new AnalyticsOutboxWorker(
                new GeneralAnalyticsOutboxService(repository, objectMapper));

        worker.record(AnalyticsEvent.formCreated(1L, 1L));

        verifyNoInteractions(repository);
        assertThat(output.getAll()).contains("stage=RECORD", "event=form_created", "code=SERIALIZATION_FAILED")
                .doesNotContain("비밀값");
    }

    @DisplayName("이벤트 준비에 실패해도 업무로 예외를 전파하지 않는다.")
    @Test
    void isolatePrepareFailure(CapturedOutput output) {
        AnalyticsEventPublisher publisher = new AnalyticsEventPublisher(mock(ApplicationEventPublisher.class));

        assertThatCode(() -> publisher.publishFormSubmitted(1L, 1L, null)).doesNotThrowAnyException();

        assertThat(output.getAll()).contains("stage=PREPARE", "code=EVENT_PREPARE_FAILED");
    }

    @DisplayName("행위 동아리 조회가 실패하거나 하나로 정해지지 않으면 동아리를 추정하지 않는다.")
    @Test
    void resolveNothingWhenActorIsAmbiguous(CapturedOutput output) {
        ClubRepository clubRepository = mock(ClubRepository.class);
        AnalyticsActorResolver resolver = new AnalyticsActorResolver(clubRepository);
        given(clubRepository.findIdsByUserId(1L)).willReturn(List.of(1L, 2L));
        given(clubRepository.findIdsByUserId(2L)).willThrow(new IllegalStateException("비밀값"));

        assertThat(resolver.findClubId(1L)).isEmpty();
        assertThat(resolver.findClubId(2L)).isEmpty();
        assertThat(output.getAll()).contains("code=ACTOR_CLUB_NOT_RESOLVED", "code=ACTOR_LOOKUP_FAILED")
                .doesNotContain("비밀값");
    }
}
