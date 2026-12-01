package ddingdong.ddingdongBE.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ddingdong.ddingdongBE.common.config.AsyncConfig;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Timeout(value = 30, unit = TimeUnit.SECONDS)
class AnalyticsOutboxExecutorTest {

    private static final int THREAD_COUNT = 2;
    private static final int QUEUE_CAPACITY = 1000;

    @DisplayName("큐가 가득 차면 요청 스레드가 대신 실행하거나 기다리지 않고 작업을 거절한다.")
    @Test
    void rejectWhenQueueIsFull() {
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) new AsyncConfig().analyticsOutboxExecutor();
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean isOverflowTaskExecuted = new AtomicBoolean();
        try {
            for (int count = 0; count < THREAD_COUNT + QUEUE_CAPACITY; count++) {
                executor.execute(() -> awaitLatch(release));
            }

            assertThatThrownBy(() -> executor.execute(() -> isOverflowTaskExecuted.set(true)))
                    .isInstanceOf(RejectedExecutionException.class);
        } finally {
            release.countDown();
            executor.shutdown();
        }
        assertThat(isOverflowTaskExecuted).isFalse();
    }

    @DisplayName("종료가 시작돼도 대기 중인 작업을 모두 끝낸다.")
    @Test
    void completeQueuedTasksOnShutdown() throws InterruptedException {
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) new AsyncConfig().analyticsOutboxExecutor();
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger completedCount = new AtomicInteger();
        for (int count = 0; count < 10; count++) {
            executor.execute(() -> {
                awaitLatch(release);
                completedCount.incrementAndGet();
            });
        }

        Thread shutdownThread = new Thread(executor::shutdown);
        shutdownThread.start();
        while (!executor.getThreadPoolExecutor().isShutdown()) {
            Thread.onSpinWait();
        }
        release.countDown();
        shutdownThread.join();

        assertThat(completedCount).hasValue(10);
    }

    @DisplayName("컨텍스트 종료 중에 커밋된 업무의 기록도 받아 EntityManagerFactory가 닫히기 전에 끝낸다.")
    @Test
    void finishTasksBeforeEntityManagerFactoryIsDestroyed() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        AtomicInteger completedCount = new AtomicInteger();
        AtomicInteger completedCountAtDestroy = new AtomicInteger(-1);
        context.register(AsyncConfig.class);
        context.registerBean("destroyAction", Runnable.class,
                () -> () -> completedCountAtDestroy.set(completedCount.get()));
        // @DependsOn이 없으면 실행기보다 늦게 생성돼 먼저 파괴되도록 AsyncConfig 뒤에 등록한다.
        context.register(EntityManagerFactoryConfig.class);
        context.registerBean("inFlightRequest", InFlightRequest.class,
                () -> new InFlightRequest(context, completedCount));
        context.refresh();

        context.close();

        assertThat(completedCountAtDestroy).hasValue(3);
    }

    private static void awaitLatch(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    @Configuration
    static class EntityManagerFactoryConfig {

        @Bean
        DisposableBean entityManagerFactory(Runnable destroyAction) {
            return destroyAction::run;
        }
    }

    /** 웹 서버의 graceful shutdown처럼 컨텍스트 종료 이벤트 이후에 작업을 제출한다. */
    private static class InFlightRequest implements SmartLifecycle {

        private final AnnotationConfigApplicationContext context;
        private final AtomicInteger completedCount;
        private boolean isRunning;

        private InFlightRequest(AnnotationConfigApplicationContext context, AtomicInteger completedCount) {
            this.context = context;
            this.completedCount = completedCount;
        }

        @Override
        public void start() {
            isRunning = true;
        }

        @Override
        public void stop() {
            ThreadPoolTaskExecutor executor = context.getBean(
                    "analyticsOutboxExecutor", ThreadPoolTaskExecutor.class);
            for (int count = 0; count < 3; count++) {
                // 실행기의 파괴가 시작돼야 끝나므로, 파괴 순서가 바뀌면 완료 건수가 달라진다.
                executor.execute(() -> {
                    while (!executor.getThreadPoolExecutor().isShutdown()) {
                        Thread.onSpinWait();
                    }
                    completedCount.incrementAndGet();
                });
            }
            isRunning = false;
        }

        @Override
        public boolean isRunning() {
            return isRunning;
        }
    }
}
