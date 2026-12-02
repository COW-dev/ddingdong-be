package ddingdong.ddingdongBE.domain.feed.service.dto.command;

import ddingdong.ddingdongBE.domain.feed.entity.Feed;
import ddingdong.ddingdongBE.domain.user.entity.User;
import lombok.Builder;

@Builder
public record UpdateFeedCommand(
    User user,
    Long feedId,
    String activityContent
) {

    public Feed toEntity() {
        return Feed.builder()
            .activityContent(activityContent)
            .build();
    }
}
