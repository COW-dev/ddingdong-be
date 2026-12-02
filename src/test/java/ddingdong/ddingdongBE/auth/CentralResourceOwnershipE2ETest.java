package ddingdong.ddingdongBE.auth;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import ddingdong.ddingdongBE.auth.controller.dto.request.SignInRequest;
import ddingdong.ddingdongBE.auth.controller.dto.response.SignInResponse;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.ClubMemberFixture;
import ddingdong.ddingdongBE.common.fixture.FeedFixture;
import ddingdong.ddingdongBE.common.fixture.FixZoneFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.clubmember.entity.ClubMember;
import ddingdong.ddingdongBE.domain.clubmember.repository.ClubMemberRepository;
import ddingdong.ddingdongBE.domain.feed.entity.Feed;
import ddingdong.ddingdongBE.domain.feed.repository.FeedRepository;
import ddingdong.ddingdongBE.domain.fixzone.entity.FixZone;
import ddingdong.ddingdongBE.domain.fixzone.repository.FixZoneRepository;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.domain.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CentralResourceOwnershipE2ETest extends NonTxTestContainerSupport {

    private static final String PASSWORD = "1234";
    private static final String UPDATED_TEXT = "수정된 내용";

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private ClubMemberRepository clubMemberRepository;

    @Autowired
    private FeedRepository feedRepository;

    @Autowired
    private FixZoneRepository fixZoneRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Club myClub;
    private Club otherClub;
    private String myToken;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        myClub = saveClub("myClub");
        otherClub = saveClub("otherClub");
        myToken = signIn("myClub");
    }

    @DisplayName("자기 동아리 동아리원의 정보를 수정할 수 있다.")
    @Test
    void updateMyClubMember() {
        ClubMember member = clubMemberRepository.save(ClubMemberFixture.createClubMember(myClub));

        updateClubMember(member).then().statusCode(204);

        assertThat(findClubMember(member).getName()).isEqualTo(UPDATED_TEXT);
    }

    @DisplayName("다른 동아리 동아리원의 정보는 수정할 수 없고 그대로 유지된다.")
    @Test
    void rejectUpdateOfOtherClubMember() {
        ClubMember member = clubMemberRepository.save(ClubMemberFixture.createClubMember(otherClub));

        updateClubMember(member).then().statusCode(400);

        assertThat(findClubMember(member).getName()).isEqualTo(member.getName());
    }

    @DisplayName("자기 동아리 피드는 수정할 수 있다.")
    @Test
    void updateMyFeed() {
        Feed feed = feedRepository.save(FeedFixture.createImageFeed(myClub, "기존 내용"));

        updateFeed(feed).then().statusCode(204);

        assertThat(findFeed(feed).getActivityContent()).isEqualTo(UPDATED_TEXT);
    }

    @DisplayName("다른 동아리 피드는 수정할 수 없고 내용이 그대로 유지된다.")
    @Test
    void rejectUpdateOfOtherClubFeed() {
        Feed feed = feedRepository.save(FeedFixture.createImageFeed(otherClub, "기존 내용"));

        updateFeed(feed).then().statusCode(403);

        assertThat(findFeed(feed).getActivityContent()).isEqualTo("기존 내용");
    }

    @DisplayName("자기 동아리 피드는 삭제할 수 있다.")
    @Test
    void deleteMyFeed() {
        Feed feed = feedRepository.save(FeedFixture.createImageFeed(myClub, "기존 내용"));

        deleteFeed(feed).then().statusCode(204);

        assertThat(feedRepository.findById(feed.getId())).isEmpty();
    }

    @DisplayName("다른 동아리 피드는 삭제할 수 없다.")
    @Test
    void rejectDeleteOfOtherClubFeed() {
        Feed feed = feedRepository.save(FeedFixture.createImageFeed(otherClub, "기존 내용"));

        deleteFeed(feed).then().statusCode(403);

        assertThat(feedRepository.findById(feed.getId())).isPresent();
    }

    @DisplayName("자기 동아리 픽스존은 상세 조회할 수 있다.")
    @Test
    void getMyFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(myClub));

        getFixZone(fixZone).then().statusCode(200);
    }

    @DisplayName("다른 동아리 픽스존은 상세 조회할 수 없다.")
    @Test
    void rejectGetOfOtherClubFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(otherClub));

        getFixZone(fixZone).then().statusCode(403);
    }

    @DisplayName("총동아리연합회 계정은 모든 동아리의 픽스존을 상세 조회할 수 있다.")
    @Test
    void adminCanGetAnyFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(otherClub));
        userRepository.save(UserFixture.createAdminUser(passwordEncoder.encode(PASSWORD)));

        getFixZone(signIn("admin123"), fixZone).then().statusCode(200);
    }

    @DisplayName("자기 동아리 픽스존은 수정할 수 있다.")
    @Test
    void updateMyFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(myClub));

        updateFixZone(fixZone).then().statusCode(204);

        assertThat(findFixZone(fixZone).getTitle()).isEqualTo(UPDATED_TEXT);
    }

    @DisplayName("다른 동아리 픽스존은 수정할 수 없고 내용이 그대로 유지된다.")
    @Test
    void rejectUpdateOfOtherClubFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(otherClub));

        updateFixZone(fixZone).then().statusCode(403);

        assertThat(findFixZone(fixZone).getTitle()).isEqualTo(fixZone.getTitle());
    }

    @DisplayName("자기 동아리 픽스존은 삭제할 수 있다.")
    @Test
    void deleteMyFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(myClub));

        deleteFixZone(fixZone).then().statusCode(204);

        assertThat(fixZoneRepository.findById(fixZone.getId())).isEmpty();
    }

    @DisplayName("다른 동아리 픽스존은 삭제할 수 없다.")
    @Test
    void rejectDeleteOfOtherClubFixZone() {
        FixZone fixZone = fixZoneRepository.save(FixZoneFixture.createFixZone(otherClub));

        deleteFixZone(fixZone).then().statusCode(403);

        assertThat(fixZoneRepository.findById(fixZone.getId())).isPresent();
    }

    private Club saveClub(String authId) {
        User user = userRepository.save(UserFixture.createClubUser(authId, passwordEncoder.encode(PASSWORD)));
        return clubRepository.save(ClubFixture.createClub(user));
    }

    private ClubMember findClubMember(ClubMember member) {
        return clubMemberRepository.findById(member.getId()).orElseThrow();
    }

    private Feed findFeed(Feed feed) {
        return feedRepository.findById(feed.getId()).orElseThrow();
    }

    private FixZone findFixZone(FixZone fixZone) {
        return fixZoneRepository.findById(fixZone.getId()).orElseThrow();
    }

    private Response updateClubMember(ClubMember member) {
        Map<String, Object> body = Map.of(
                "name", UPDATED_TEXT,
                "studentNumber", "60001234",
                "phoneNumber", "010-1234-5678",
                "position", "MEMBER",
                "department", "학과");
        return given().header("Authorization", "Bearer " + myToken)
                .contentType(ContentType.JSON)
                .body(body)
                .patch("/server/central/my/club-members/{clubMemberId}", member.getId());
    }

    private Response updateFeed(Feed feed) {
        return given().header("Authorization", "Bearer " + myToken)
                .contentType(ContentType.JSON)
                .body(Map.of("activityContent", UPDATED_TEXT))
                .put("/server/central/my/feeds/{feedId}", feed.getId());
    }

    private Response deleteFeed(Feed feed) {
        return given().header("Authorization", "Bearer " + myToken)
                .delete("/server/central/my/feeds/{feedId}", feed.getId());
    }

    private Response getFixZone(FixZone fixZone) {
        return getFixZone(myToken, fixZone);
    }

    private Response getFixZone(String token, FixZone fixZone) {
        return given().header("Authorization", "Bearer " + token)
                .get("/server/central/fix-zones/{fixZoneId}", fixZone.getId());
    }

    private Response updateFixZone(FixZone fixZone) {
        return given().header("Authorization", "Bearer " + myToken)
                .contentType(ContentType.JSON)
                .body(Map.of("title", UPDATED_TEXT, "content", UPDATED_TEXT, "images", List.of()))
                .patch("/server/central/fix-zones/{fixZoneId}", fixZone.getId());
    }

    private Response deleteFixZone(FixZone fixZone) {
        return given().header("Authorization", "Bearer " + myToken)
                .delete("/server/central/fix-zones/{fixZoneId}", fixZone.getId());
    }

    private String signIn(String authId) {
        return given().contentType(ContentType.JSON)
                .body(new SignInRequest(authId, PASSWORD))
                .post("/server/auth/sign-in")
                .then().statusCode(200)
                .extract().as(SignInResponse.class).getToken();
    }
}
