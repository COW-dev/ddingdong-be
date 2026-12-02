package ddingdong.ddingdongBE.domain.formapplication.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import ddingdong.ddingdongBE.auth.controller.dto.request.SignInRequest;
import ddingdong.ddingdongBE.auth.controller.dto.response.SignInResponse;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.ClubMemberFixture;
import ddingdong.ddingdongBE.common.fixture.FormApplicationFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.clubmember.entity.ClubMember;
import ddingdong.ddingdongBE.domain.clubmember.repository.ClubMemberRepository;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormApplicationRepository;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CentralFormApplicationAuthorityE2ETest extends NonTxTestContainerSupport {

    private static final String PASSWORD = "1234";
    private static final Long UNKNOWN_ID = 999999L;

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private ClubMemberRepository clubMemberRepository;

    @Autowired
    private FormRepository formRepository;

    @Autowired
    private FormApplicationRepository formApplicationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Club myClub;
    private Form myForm;
    private Form myOtherForm;
    private Form otherClubForm;
    private String myToken;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        myClub = saveClub("myClub");
        myForm = formRepository.save(FormFixture.createForm(myClub));
        myOtherForm = formRepository.save(FormFixture.createForm(myClub));
        otherClubForm = formRepository.save(FormFixture.createForm(saveClub("otherClub")));
        myToken = signIn("myClub");
    }

    @DisplayName("자기 동아리 폼에 속한 지원서들의 합불 상태를 변경할 수 있다.")
    @Test
    void updateStatusOfMyFormApplications() {
        FormApplication first = saveApplication(myForm);
        FormApplication second = saveApplication(myForm);

        updateStatus(myToken, myForm, List.of(first.getId(), second.getId())).then().statusCode(204);

        assertStatus(first, FormApplicationStatus.FIRST_PASS);
        assertStatus(second, FormApplicationStatus.FIRST_PASS);
    }

    @DisplayName("같은 지원서 ID가 중복되어도 합불 처리에 성공한다.")
    @Test
    void updateStatusWithDuplicatedIds() {
        FormApplication application = saveApplication(myForm);

        updateStatus(myToken, myForm, List.of(application.getId(), application.getId())).then().statusCode(204);

        assertStatus(application, FormApplicationStatus.FIRST_PASS);
    }

    @DisplayName("합불 처리할 지원서가 없는 요청은 변경 없이 성공한다.")
    @Test
    void updateStatusWithEmptyIds() {
        updateStatus(myToken, myForm, List.of()).then().statusCode(204);
    }

    @DisplayName("다른 동아리 폼의 지원서는 합불 상태를 변경할 수 없다.")
    @Test
    void rejectStatusUpdateOfOtherClubForm() {
        FormApplication application = saveApplication(otherClubForm);

        updateStatus(myToken, otherClubForm, List.of(application.getId())).then().statusCode(401);

        assertStatus(application, FormApplicationStatus.SUBMITTED);
    }

    @DisplayName("자기 폼 경로에 다른 동아리 지원서를 섞으면 자기 지원서까지 모두 변경되지 않는다.")
    @Test
    void rejectStatusUpdateMixedWithOtherClubApplication() {
        FormApplication myApplication = saveApplication(myForm);
        FormApplication otherApplication = saveApplication(otherClubForm);

        updateStatus(myToken, myForm, List.of(myApplication.getId(), otherApplication.getId()))
                .then().statusCode(404);

        assertStatus(myApplication, FormApplicationStatus.SUBMITTED);
        assertStatus(otherApplication, FormApplicationStatus.SUBMITTED);
    }

    @DisplayName("같은 동아리의 지원서라도 요청한 폼에 속하지 않으면 합불 상태를 변경할 수 없다.")
    @Test
    void rejectStatusUpdateOfAnotherFormInMyClub() {
        FormApplication application = saveApplication(myOtherForm);

        updateStatus(myToken, myForm, List.of(application.getId())).then().statusCode(404);

        assertStatus(application, FormApplicationStatus.SUBMITTED);
    }

    @DisplayName("존재하지 않는 지원서가 섞이면 나머지 지원서의 합불 상태도 변경되지 않는다.")
    @Test
    void rejectStatusUpdateMixedWithUnknownApplication() {
        FormApplication application = saveApplication(myForm);

        updateStatus(myToken, myForm, List.of(application.getId(), UNKNOWN_ID)).then().statusCode(404);

        assertStatus(application, FormApplicationStatus.SUBMITTED);
    }

    @DisplayName("동아리가 없는 관리자는 지원서의 합불 상태를 변경할 수 없다.")
    @Test
    void rejectStatusUpdateByAdmin() {
        FormApplication application = saveApplication(myForm);

        updateStatus(adminToken(), myForm, List.of(application.getId())).then().statusCode(404);

        assertStatus(application, FormApplicationStatus.SUBMITTED);
    }

    @DisplayName("자기 동아리 폼에 속한 지원서에 메모할 수 있다.")
    @Test
    void updateNoteOfMyFormApplication() {
        FormApplication application = saveApplication(myForm);

        updateNote(myToken, myForm, application.getId()).then().statusCode(204);

        assertThat(findNote(application)).isEqualTo("메모");
    }

    @DisplayName("다른 동아리 폼의 지원서에는 메모할 수 없다.")
    @Test
    void rejectNoteUpdateOfOtherClubForm() {
        FormApplication application = saveApplication(otherClubForm);

        updateNote(myToken, otherClubForm, application.getId()).then().statusCode(401);

        assertThat(findNote(application)).isNull();
    }

    @DisplayName("자기 폼 경로로 다른 동아리 지원서에 메모할 수 없다.")
    @Test
    void rejectNoteUpdateOfOtherClubApplicationThroughMyForm() {
        FormApplication application = saveApplication(otherClubForm);

        updateNote(myToken, myForm, application.getId()).then().statusCode(404);

        assertThat(findNote(application)).isNull();
    }

    @DisplayName("동아리가 없는 관리자는 지원서에 메모할 수 없다.")
    @Test
    void rejectNoteUpdateByAdmin() {
        FormApplication application = saveApplication(myForm);

        updateNote(adminToken(), myForm, application.getId()).then().statusCode(404);

        assertThat(findNote(application)).isNull();
    }

    @DisplayName("자기 동아리 폼에 속한 지원서를 상세 조회할 수 있다.")
    @Test
    void getDetailOfMyFormApplication() {
        FormApplication application = saveApplication(myForm);

        String name = getDetail(myToken, myForm, application.getId())
                .then().statusCode(200).extract().path("name");

        assertThat(name).isEqualTo(application.getName());
    }

    @DisplayName("자기 폼 경로로 다른 동아리 지원자의 개인정보를 조회할 수 없다.")
    @Test
    void rejectDetailOfOtherClubApplicationThroughMyForm() {
        FormApplication application = saveApplication(otherClubForm);

        String body = getDetail(myToken, myForm, application.getId())
                .then().statusCode(404).extract().asString();

        assertThat(body).doesNotContain(application.getStudentNumber(), application.getEmail());
    }

    @DisplayName("다른 동아리 지원서와 존재하지 않는 지원서의 상세 조회 실패 응답은 구분되지 않는다.")
    @Test
    void hideExistenceOfOtherClubApplication() {
        FormApplication application = saveApplication(otherClubForm);

        String otherClubMessage = getDetail(myToken, myForm, application.getId())
                .then().statusCode(404).extract().path("message");
        String unknownMessage = getDetail(myToken, myForm, UNKNOWN_ID)
                .then().statusCode(404).extract().path("message");

        assertThat(otherClubMessage.replace(application.getId().toString(), ""))
                .isEqualTo(unknownMessage.replace(UNKNOWN_ID.toString(), ""));
    }

    @DisplayName("다른 동아리 폼의 합격자는 어떤 방식으로도 연동할 수 없고 기존 동아리원이 유지된다.")
    @ParameterizedTest
    @ValueSource(strings = {"APPEND", "REPLACE"})
    void rejectMemberRegistrationOfOtherClubForm(String mode) {
        ClubMember originMember = clubMemberRepository.save(ClubMemberFixture.createClubMember(myClub));
        formApplicationRepository.save(FormFixture.createFormApplicationFinalPass(otherClubForm));

        given().header("Authorization", "Bearer " + myToken)
                .queryParam("mode", mode)
                .post("/server/central/my/forms/{formId}/members/register-applicants", otherClubForm.getId())
                .then().statusCode(401);

        assertThat(clubMemberRepository.findByClubId(myClub.getId()))
                .extracting(ClubMember::getId)
                .containsExactly(originMember.getId());
    }

    private Club saveClub(String authId) {
        User user = userRepository.save(UserFixture.createClubUser(authId, passwordEncoder.encode(PASSWORD)));
        return clubRepository.save(ClubFixture.createClub(user));
    }

    private FormApplication saveApplication(Form form) {
        return formApplicationRepository.save(FormApplicationFixture.create(form));
    }

    private String adminToken() {
        userRepository.save(UserFixture.createAdminUser(passwordEncoder.encode(PASSWORD)));
        return signIn("admin123");
    }

    private Response updateStatus(String token, Form form, List<Long> applicationIds) {
        return given().header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of("applicationIds", applicationIds, "status", "FIRST_PASS"))
                .patch("/server/central/my/forms/{formId}/applications", form.getId());
    }

    private Response updateNote(String token, Form form, Long applicationId) {
        return given().header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of("note", "메모"))
                .patch("/server/central/my/forms/{formId}/applications/{applicationId}",
                        form.getId(), applicationId);
    }

    private Response getDetail(String token, Form form, Long applicationId) {
        return given().header("Authorization", "Bearer " + token)
                .get("/server/central/my/forms/{formId}/applications/{applicationId}",
                        form.getId(), applicationId);
    }

    private void assertStatus(FormApplication application, FormApplicationStatus status) {
        assertThat(formApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(status);
    }

    private String findNote(FormApplication application) {
        return formApplicationRepository.findById(application.getId()).orElseThrow().getNote();
    }

    private String signIn(String authId) {
        return given().contentType(ContentType.JSON)
                .body(new SignInRequest(authId, PASSWORD))
                .post("/server/auth/sign-in")
                .then().statusCode(200)
                .extract().as(SignInResponse.class).getToken();
    }
}
