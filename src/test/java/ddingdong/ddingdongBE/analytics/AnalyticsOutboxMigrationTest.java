package ddingdong.ddingdongBE.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ddingdong.ddingdongBE.analytics.entity.AnalyticsEventName;
import ddingdong.ddingdongBE.analytics.entity.AnalyticsOutbox;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.testcontainers.containers.MySQLContainer;

class AnalyticsOutboxMigrationTest {

    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.6");
    private static JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void migrate() {
        MYSQL.start();
        Flyway flyway = Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .baselineVersion("64")
                .target("65")
                .load();
        flyway.baseline();
        assertThat(flyway.migrate().migrationsExecuted).isEqualTo(1);
        jdbcTemplate = new JdbcTemplate(createDataSource(""));
    }

    @AfterAll
    static void stop() {
        MYSQL.stop();
    }

    @BeforeEach
    void clear() {
        jdbcTemplate.execute("TRUNCATE analytics_outbox");
    }

    @DisplayName("전송 대상 조회 인덱스는 전송 상태, 다음 시도 시각, 식별자 순서다.")
    @Test
    void createDeliveryIndex() {
        List<String> columns = jdbcTemplate.queryForList("""
                SELECT column_name FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'analytics_outbox'
                AND index_name = 'idx_analytics_outbox_delivery'
                ORDER BY seq_in_index
                """, String.class);

        assertThat(columns).containsExactly("delivery_status", "next_attempt_at", "id");
    }

    @DisplayName("사용자와 기기 식별자가 둘 다 있거나 둘 다 없으면 DB가 저장을 거부한다.")
    @ParameterizedTest
    @CsvSource(value = {"NULL,NULL", "'club-1','device'"}, quoteCharacter = '"')
    void rejectInvalidIdentifier(String userId, String deviceId) {
        assertThatThrownBy(() -> jdbcTemplate.execute("""
                INSERT INTO analytics_outbox (id, event_name, user_id, device_id, properties, occurred_at,
                                              delivery_status, attempt_count, next_attempt_at)
                VALUES (UUID_TO_BIN(UUID()), 'form_created', %s, %s, '{}', NOW(3), 'PENDING', 0, NOW(3))
                """.formatted(userId, deviceId)))
                .hasMessageContaining("ck_analytics_outbox_identifier");
    }

    @DisplayName("사용자와 기기 식별자가 둘 다 있거나 둘 다 없으면 엔티티를 만들 수 없다.")
    @ParameterizedTest
    @CsvSource(value = {"NULL,NULL", "club-1,device"}, nullValues = "NULL")
    void rejectInvalidEntityIdentifier(String userId, String deviceId) {
        assertThatThrownBy(() -> AnalyticsOutbox.createPending(
                UUID.randomUUID(), AnalyticsEventName.FORM_CREATED, userId, deviceId, "{}", Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @DisplayName("엔티티는 마이그레이션 스키마 검증을 통과하고 JVM과 커넥션 시간대에 관계없이 UTC 밀리초로 저장된다.")
    @ParameterizedTest
    @CsvSource({
            "Asia/Seoul, ''",
            "UTC, ''",
            "America/New_York, connectionTimeZone=Asia/Seoul",
            "Asia/Seoul, connectionTimeZone=UTC",
            "UTC, serverTimezone=Asia/Seoul",
            "America/New_York, connectionTimeZone=Asia/Seoul&forceConnectionTimeZoneToSession=true"
    })
    void storeUtcMillis(String jvmTimeZone, String urlParameters) {
        TimeZone originTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone(jvmTimeZone));
        LocalContainerEntityManagerFactoryBean factoryBean = createFactoryBean(urlParameters);
        try {
            factoryBean.afterPropertiesSet();
            EntityManagerFactory factory = factoryBean.getObject();
            UUID id = UUID.randomUUID();
            AnalyticsOutbox outbox = AnalyticsOutbox.createPending(id, AnalyticsEventName.FORM_CREATED,
                    "club-1", null, "{\"form_id\":1}", Instant.parse("2026-12-01T15:30:45.123Z"));
            try (EntityManager entityManager = factory.createEntityManager()) {
                entityManager.getTransaction().begin();
                entityManager.persist(outbox);
                entityManager.getTransaction().commit();
            }

            Map<String, Object> row = jdbcTemplate.queryForMap("""
                    SELECT BIN_TO_UUID(id) AS id,
                           CAST(occurred_at AS CHAR) AS occurred_at,
                           CAST(next_attempt_at AS CHAR) AS next_attempt_at,
                           JSON_TYPE(properties) AS json_type
                    FROM analytics_outbox
                    """);
            assertThat(row).containsEntry("id", id.toString())
                    .containsEntry("occurred_at", "2026-12-01 15:30:45.123")
                    .containsEntry("next_attempt_at", "2026-12-01 15:30:45.123")
                    .containsEntry("json_type", "OBJECT");
            try (EntityManager entityManager = factory.createEntityManager()) {
                assertThat(entityManager.find(AnalyticsOutbox.class, id).getOccurredAt())
                        .isEqualTo(outbox.getOccurredAt());
            }
        } finally {
            factoryBean.destroy();
            TimeZone.setDefault(originTimeZone);
        }
    }

    private static LocalContainerEntityManagerFactoryBean createFactoryBean(String urlParameters) {
        LocalContainerEntityManagerFactoryBean factoryBean = new LocalContainerEntityManagerFactoryBean();
        factoryBean.setDataSource(createDataSource(urlParameters));
        factoryBean.setManagedTypes(PersistenceManagedTypes.of(AnalyticsOutbox.class.getName()));
        factoryBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factoryBean.setJpaPropertyMap(Map.of(
                "hibernate.hbm2ddl.auto", "validate",
                "hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
        return factoryBean;
    }

    private static DriverManagerDataSource createDataSource(String urlParameters) {
        String separator = MYSQL.getJdbcUrl().contains("?") ? "&" : "?";
        String url = urlParameters.isEmpty() ? MYSQL.getJdbcUrl() : MYSQL.getJdbcUrl() + separator + urlParameters;
        return new DriverManagerDataSource(url, MYSQL.getUsername(), MYSQL.getPassword());
    }
}
