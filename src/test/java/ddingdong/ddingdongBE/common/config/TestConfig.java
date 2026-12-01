package ddingdong.ddingdongBE.common.config;

import ddingdong.ddingdongBE.common.support.DataInitializer;
import ddingdong.ddingdongBE.email.FakeSesClient;
import ddingdong.ddingdongBE.email.infrastructure.SesClientPort;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;

@TestConfiguration
@Import(DataInitializer.class)
public class TestConfig {

    @Bean
    @Primary
    public SesClientPort fakeSesClient() {
        return new FakeSesClient();
    }

    /**
     * 비동기 기록이 테스트 정리 이후에 행을 남기지 않도록 분석 실행기를 즉시 실행으로 교체한다.
     */
    @Bean
    public static BeanDefinitionRegistryPostProcessor syncAnalyticsOutboxExecutor() {
        return registry -> {
            String executorBeanName = "analyticsOutboxExecutor";
            if (registry.containsBeanDefinition(executorBeanName)) {
                registry.removeBeanDefinition(executorBeanName);
                registry.registerBeanDefinition(executorBeanName,
                        BeanDefinitionBuilder.genericBeanDefinition(SyncTaskExecutor.class).getBeanDefinition());
            }
        };
    }
}
