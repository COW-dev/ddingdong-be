package ddingdong.ddingdongBE.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.hibernate.type.descriptor.jdbc.LocalDateTimeJdbcType;
import org.springframework.data.domain.Persistable;

/**
 * 시각 컬럼은 모두 UTC다. JVM·커넥션 타임존에 따라 값이 변환되지 않도록 LocalDateTime을 드라이버에 직접 전달한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "analytics_outbox", indexes = {
        @Index(name = "idx_analytics_outbox_delivery", columnList = "deliveryStatus,nextAttemptAt,id")})
public class AnalyticsOutbox implements Persistable<UUID> {

    @Id
    @Column(length = 16)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String eventName;

    @Column(length = 100)
    private String userId;

    @Column(length = 36)
    private String deviceId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "json")
    private String properties;

    @JdbcType(LocalDateTimeJdbcType.class)
    @Column(nullable = false, columnDefinition = "DATETIME(3)")
    private LocalDateTime occurredAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private AnalyticsDeliveryStatus deliveryStatus;

    @Column(nullable = false)
    private int attemptCount;

    @JdbcType(LocalDateTimeJdbcType.class)
    @Column(nullable = false, columnDefinition = "DATETIME(3)")
    private LocalDateTime nextAttemptAt;

    @JdbcType(LocalDateTimeJdbcType.class)
    @Column(columnDefinition = "DATETIME(3)")
    private LocalDateTime firstAttemptedAt;

    @Column(length = 100)
    private String lastErrorCode;

    @JdbcType(LocalDateTimeJdbcType.class)
    @Column(columnDefinition = "DATETIME(3)")
    private LocalDateTime sentAt;

    @Transient
    @Getter(AccessLevel.NONE)
    private boolean isNewEntity = true;

    @Builder
    private AnalyticsOutbox(UUID id, String eventName, String userId, String deviceId, String properties,
                            LocalDateTime occurredAt, AnalyticsDeliveryStatus deliveryStatus, int attemptCount,
                            LocalDateTime nextAttemptAt) {
        if ((userId == null) == (deviceId == null)) {
            throw new IllegalArgumentException("userId와 deviceId 중 하나만 있어야 합니다.");
        }
        this.id = id;
        this.eventName = eventName;
        this.userId = userId;
        this.deviceId = deviceId;
        this.properties = properties;
        this.occurredAt = occurredAt;
        this.deliveryStatus = deliveryStatus;
        this.attemptCount = attemptCount;
        this.nextAttemptAt = nextAttemptAt;
    }

    public static AnalyticsOutbox createPending(UUID id, AnalyticsEventName eventName, String userId, String deviceId,
                                                String properties, Instant occurredAt) {
        LocalDateTime occurredAtUtc = LocalDateTime.ofInstant(occurredAt, ZoneOffset.UTC);
        return AnalyticsOutbox.builder()
                .id(id)
                .eventName(eventName.getValue())
                .userId(userId)
                .deviceId(deviceId)
                .properties(properties)
                .occurredAt(occurredAtUtc)
                .deliveryStatus(AnalyticsDeliveryStatus.PENDING)
                .attemptCount(0)
                .nextAttemptAt(occurredAtUtc)
                .build();
    }

    @Override
    public boolean isNew() {
        return isNewEntity;
    }

    @PostPersist
    @PostLoad
    private void markNotNew() {
        this.isNewEntity = false;
    }
}
