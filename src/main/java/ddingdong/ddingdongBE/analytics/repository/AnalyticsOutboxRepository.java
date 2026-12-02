package ddingdong.ddingdongBE.analytics.repository;

import ddingdong.ddingdongBE.analytics.entity.AnalyticsOutbox;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AnalyticsOutboxRepository extends JpaRepository<AnalyticsOutbox, UUID> {

}
