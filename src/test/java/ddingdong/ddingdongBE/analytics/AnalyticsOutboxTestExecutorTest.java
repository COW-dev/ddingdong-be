package ddingdong.ddingdongBE.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnalyticsOutboxTestExecutorTest extends NonTxTestContainerSupport {

    @Autowired
    private Executor analyticsOutboxExecutor;

    @Autowired
    private Executor emailAsyncExecutor;

    @DisplayName("테스트 환경에서는 분석 실행기만 즉시 실행으로 바뀌고 이메일 실행기는 유지된다.")
    @Test
    void replaceOnlyAnalyticsExecutor() {
        assertThat(analyticsOutboxExecutor).isInstanceOf(SyncTaskExecutor.class);
        assertThat(emailAsyncExecutor).isInstanceOf(ThreadPoolTaskExecutor.class);
    }
}
