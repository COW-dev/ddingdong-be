package ddingdong.ddingdongBE.domain.form.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import ddingdong.ddingdongBE.auth.controller.dto.request.SignInRequest;
import ddingdong.ddingdongBE.auth.controller.dto.response.SignInResponse;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.FormEmailSendHistoryFixture;
import ddingdong.ddingdongBE.common.fixture.FormFieldFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.entity.FormEmailSendHistory;
import ddingdong.ddingdongBE.domain.form.entity.FormField;
import ddingdong.ddingdongBE.domain.form.repository.FormEmailSendHistoryRepository;
import ddingdong.ddingdongBE.domain.form.repository.FormFieldRepository;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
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
class CentralFormOwnershipE2ETest extends NonTxTestContainerSupport {

    private static final String PASSWORD = "1234";
    private static final String UPDATED_TITLE = "수정된 제목";

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private FormRepository formRepository;

    @Autowired
    private FormFieldRepository formFieldRepository;

    @Autowired
    private FormEmailSendHistoryRepository formEmailSendHistoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Form myForm;
    private Form otherClubForm;
    private String myToken;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        myForm = formRepository.save(FormFixture.createForm(saveClub("myClub")));
        otherClubForm = formRepository.save(FormFixture.createForm(saveClub("otherClub")));
        myToken = signIn("myClub");
    }

    @DisplayName("자기 동아리 폼은 수정할 수 있다.")
    @Test
    void updateMyForm() {
        updateForm(myToken, myForm).then().statusCode(204);

        assertThat(findTitle(myForm)).isEqualTo(UPDATED_TITLE);
    }

    @DisplayName("다른 동아리 폼은 수정할 수 없고 내용이 그대로 유지된다.")
    @Test
    void rejectUpdateOfOtherClubForm() {
        String originTitle = otherClubForm.getTitle();

        updateForm(myToken, otherClubForm).then().statusCode(401);

        assertThat(findTitle(otherClubForm)).isEqualTo(originTitle);
    }

    @DisplayName("자기 동아리 폼 문항의 객관식 통계를 조회할 수 있다.")
    @Test
    void getMultipleChoiceStatisticsOfMyForm() {
        FormField field = formFieldRepository.save(FormFieldFixture.create(myForm));

        getMultipleChoiceStatistics(myToken, field).then().statusCode(200);
    }

    @DisplayName("다른 동아리 폼 문항의 객관식 통계는 조회할 수 없다.")
    @Test
    void rejectMultipleChoiceStatisticsOfOtherClubForm() {
        FormField field = formFieldRepository.save(FormFieldFixture.create(otherClubForm));

        getMultipleChoiceStatistics(myToken, field).then().statusCode(401);
    }

    @DisplayName("자기 동아리 폼 문항의 서술형 답변을 조회할 수 있다.")
    @Test
    void getTextStatisticsOfMyForm() {
        FormField field = formFieldRepository.save(FormFieldFixture.createTextField(myForm));

        getTextStatistics(myToken, field).then().statusCode(200);
    }

    @DisplayName("다른 동아리 폼 문항의 서술형 답변은 조회할 수 없다.")
    @Test
    void rejectTextStatisticsOfOtherClubForm() {
        FormField field = formFieldRepository.save(FormFieldFixture.createTextField(otherClubForm));

        getTextStatistics(myToken, field).then().statusCode(401);
    }

    @DisplayName("자기 동아리 폼의 이메일 전송 건수를 조회할 수 있다.")
    @Test
    void getEmailSendCountOfMyForm() {
        FormEmailSendHistory history = saveEmailSendHistory(myForm);

        getEmailSendCount(myToken, history).then().statusCode(200);
    }

    @DisplayName("다른 동아리 폼의 이메일 전송 건수는 조회할 수 없다.")
    @Test
    void rejectEmailSendCountOfOtherClubForm() {
        FormEmailSendHistory history = saveEmailSendHistory(otherClubForm);

        getEmailSendCount(myToken, history).then().statusCode(401);
    }

    @DisplayName("자기 동아리 폼의 이메일 전송 현황 요약을 조회할 수 있다.")
    @Test
    void getEmailSendStatusOverviewOfMyForm() {
        getEmailSendStatusOverview(myToken, myForm).then().statusCode(200);
    }

    @DisplayName("다른 동아리 폼의 이메일 전송 현황 요약은 조회할 수 없다.")
    @Test
    void rejectEmailSendStatusOverviewOfOtherClubForm() {
        getEmailSendStatusOverview(myToken, otherClubForm).then().statusCode(401);
    }

    @DisplayName("자기 동아리 폼의 이메일 전송 대상자 현황을 조회할 수 있다.")
    @Test
    void getEmailSendStatusOfMyForm() {
        getEmailSendStatus(myToken, myForm).then().statusCode(200);
    }

    @DisplayName("다른 동아리 폼의 이메일 전송 대상자 현황은 조회할 수 없다.")
    @Test
    void rejectEmailSendStatusOfOtherClubForm() {
        getEmailSendStatus(myToken, otherClubForm).then().statusCode(401);
    }

    @DisplayName("동아리가 없는 관리자 계정은 폼 통계와 이메일 현황을 조회할 수 없다.")
    @Test
    void rejectAdminWithoutClub() {
        String adminToken = adminToken();
        FormField textField = formFieldRepository.save(FormFieldFixture.createTextField(myForm));

        getTextStatistics(adminToken, textField).then().statusCode(404);
        getEmailSendStatus(adminToken, myForm).then().statusCode(404);
    }

    private Club saveClub(String authId) {
        User user = userRepository.save(UserFixture.createClubUser(authId, passwordEncoder.encode(PASSWORD)));
        return clubRepository.save(ClubFixture.createClub(user));
    }

    private FormEmailSendHistory saveEmailSendHistory(Form form) {
        return formEmailSendHistoryRepository.save(FormEmailSendHistoryFixture.createFirstPass(form));
    }

    private String findTitle(Form form) {
        return formRepository.findById(form.getId()).orElseThrow().getTitle();
    }

    private String adminToken() {
        userRepository.save(UserFixture.createAdminUser(passwordEncoder.encode(PASSWORD)));
        return signIn("admin123");
    }

    private Response updateForm(String token, Form form) {
        Map<String, Object> body = Map.of(
                "title", UPDATED_TITLE,
                "startDate", "2099-01-01",
                "endDate", "2099-01-02",
                "hasInterview", false,
                "sections", List.of("공통"),
                "formFields", List.of());
        return given().header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(body)
                .put("/server/central/my/forms/{formId}", form.getId());
    }

    private Response getMultipleChoiceStatistics(String token, FormField field) {
        return given().header("Authorization", "Bearer " + token)
                .queryParam("fieldId", field.getId())
                .get("/server/central/my/forms/statistics/multiple-choice");
    }

    private Response getTextStatistics(String token, FormField field) {
        return given().header("Authorization", "Bearer " + token)
                .queryParam("fieldId", field.getId())
                .get("/server/central/my/forms/statistics/text");
    }

    private Response getEmailSendCount(String token, FormEmailSendHistory history) {
        return given().header("Authorization", "Bearer " + token)
                .get("/server/central/my/forms/emails/{formEmailSendHistoryId}/counts", history.getId());
    }

    private Response getEmailSendStatusOverview(String token, Form form) {
        return given().header("Authorization", "Bearer " + token)
                .get("/server/central/my/forms/{formId}/emails/status/overview", form.getId());
    }

    private Response getEmailSendStatus(String token, Form form) {
        return given().header("Authorization", "Bearer " + token)
                .queryParam("status", "FIRST_PASS")
                .get("/server/central/my/forms/{formId}/emails/status", form.getId());
    }

    private String signIn(String authId) {
        return given().contentType(ContentType.JSON)
                .body(new SignInRequest(authId, PASSWORD))
                .post("/server/auth/sign-in")
                .then().statusCode(200)
                .extract().as(SignInResponse.class).getToken();
    }
}
