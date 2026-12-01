package ddingdong.ddingdongBE.analytics.service;

import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 인증된 계정의 동아리 ID를 조회한다. 조회 실패가 업무를 롤백시키지 않도록 업무 트랜잭션 시작 전에 호출해야 한다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyticsActorResolver {

    private final ClubRepository clubRepository;

    public Optional<Long> findClubId(Long userId) {
        try {
            List<Long> clubIds = clubRepository.findIdsByUserId(userId);
            if (clubIds.size() == 1) {
                return Optional.of(clubIds.get(0));
            }
            log.warn("분석 이벤트 생략 : stage=ACTOR, code=ACTOR_CLUB_NOT_RESOLVED");
        } catch (RuntimeException exception) {
            log.error("분석 이벤트 생략 : stage=ACTOR, code=ACTOR_LOOKUP_FAILED");
        }
        return Optional.empty();
    }
}
