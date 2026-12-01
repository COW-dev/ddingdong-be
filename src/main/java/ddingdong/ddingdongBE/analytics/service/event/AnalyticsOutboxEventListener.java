package ddingdong.ddingdongBE.analytics.service.event;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyticsOutboxEventListener {

    private final Executor analyticsOutboxExecutor;
    private final AnalyticsOutboxWorker analyticsOutboxWorker;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void submit(AnalyticsEvent event) {
        try {
            analyticsOutboxExecutor.execute(() -> analyticsOutboxWorker.record(event));
        } catch (RejectedExecutionException exception) {
            log.error("분석 이벤트 처리 실패 : stage=SUBMIT, event={}, code=EXECUTOR_REJECTED",
                    event.eventName().getValue());
        } catch (RuntimeException exception) {
            log.error("분석 이벤트 처리 실패 : stage=SUBMIT, event={}, code=SUBMIT_FAILED",
                    event.eventName().getValue());
        }
    }
}
