package ddingdong.ddingdongBE.common.exception;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import ddingdong.ddingdongBE.auth.controller.dto.request.SignInRequest;
import ddingdong.ddingdongBE.auth.controller.dto.response.SignInResponse;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.domain.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClientErrorStatusE2ETest extends NonTxTestContainerSupport {

    private static final String AUTH_ID = "myClub";
    private static final String PASSWORD = "1234";

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private FormRepository formRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Form form;
    private String token;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        User user = userRepository.save(UserFixture.createClubUser(AUTH_ID, passwordEncoder.encode(PASSWORD)));
        Club club = clubRepository.save(ClubFixture.createClub(user));
        form = formRepository.save(FormFixture.createForm(club));
        token = signIn();
    }

    @DisplayName("요청 파라미터에 허용되지 않은 값을 보내면 400을 응답한다.")
    @Test
    void invalidParameterValue() {
        assertError(authorized().queryParam("sort", "ABC").get(applicationsPath()),
                400, "요청 값의 형식이 올바르지 않습니다: sort");
    }

    @DisplayName("숫자여야 하는 경로 값에 문자를 보내면 400을 응답한다.")
    @Test
    void invalidPathValue() {
        assertError(authorized().get("/server/central/my/forms/abc/applications"),
                400, "요청 값의 형식이 올바르지 않습니다: formId");
    }

    @DisplayName("필수 파라미터를 보내지 않으면 400을 응답한다.")
    @Test
    void missingParameter() {
        assertError(given().get("/server/forms/{formId}", form.getId()),
                400, "필수 파라미터가 누락되었습니다: section");
    }

    @DisplayName("필수 헤더를 보내지 않으면 400을 응답한다.")
    @Test
    void missingHeader() {
        assertError(authorized().delete("/server/feeds/1/comments/1"),
                400, "필수 헤더가 누락되었습니다: X-Anonymous-UUID");
    }

    @DisplayName("요청 본문이 비어 있거나 JSON 문법에 맞지 않으면 400을 응답한다.")
    @ParameterizedTest
    @ValueSource(strings = {"", "{bad"})
    void unreadableBody(String body) {
        assertError(authorized().contentType(ContentType.JSON).body(body).patch(applicationsPath()),
                400, "요청 본문이 없거나 형식이 올바르지 않습니다.");
    }

    @DisplayName("존재하지 않는 경로를 요청하면 404를 응답한다.")
    @Test
    void unknownPath() {
        assertError(authorized().get("/server/central/no-such-url"), 404, "존재하지 않는 경로입니다.");
    }

    @DisplayName("지원하지 않는 HTTP 메서드로 요청하면 405와 함께 지원하는 메서드를 알려준다.")
    @Test
    void unsupportedMethod() {
        Response response = authorized().delete(applicationsPath());

        assertError(response, 405, "지원하지 않는 HTTP 메서드입니다.");
        assertThat(response.getHeader("Allow")).contains("GET", "PATCH");
    }

    @DisplayName("지원하지 않는 Content-Type으로 요청하면 415를 응답한다.")
    @Test
    void unsupportedContentType() {
        assertError(authorized().contentType(ContentType.TEXT).body("본문").patch(applicationsPath()),
                415, "지원하지 않는 Content-Type입니다.");
    }

    private String applicationsPath() {
        return "/server/central/my/forms/" + form.getId() + "/applications";
    }

    private RequestSpecification authorized() {
        return given().header("Authorization", "Bearer " + token);
    }

    private void assertError(Response response, int status, String message) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.jsonPath().getInt("status")).isEqualTo(status);
        assertThat(response.jsonPath().getString("message")).isEqualTo(message);
    }

    private String signIn() {
        return given().contentType(ContentType.JSON)
                .body(new SignInRequest(AUTH_ID, PASSWORD))
                .post("/server/auth/sign-in")
                .then().statusCode(200)
                .extract().as(SignInResponse.class).getToken();
    }
}
