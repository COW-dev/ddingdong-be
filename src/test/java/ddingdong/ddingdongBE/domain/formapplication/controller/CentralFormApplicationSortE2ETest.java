package ddingdong.ddingdongBE.domain.formapplication.controller;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import ddingdong.ddingdongBE.auth.controller.dto.request.SignInRequest;
import ddingdong.ddingdongBE.auth.controller.dto.response.SignInResponse;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.FormApplicationFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormApplicationRepository;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.domain.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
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
class CentralFormApplicationSortE2ETest extends NonTxTestContainerSupport {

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
    private FormApplicationRepository formApplicationRepository;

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

    @DisplayName("정렬 기준을 지정하지 않으면 지원자 명단은 먼저 지원한 순서대로 조회된다.")
    @Test
    void sortBySubmittedOrderByDefault() {
        saveApplications("하지원", "김띵동", "박명지");

        assertThat(getApplications(Map.of()).getList("formApplications.name", String.class))
                .containsExactly("하지원", "김띵동", "박명지");
    }

    @DisplayName("지원 순서로 정렬하면 지원자 명단은 먼저 지원한 순서대로 조회된다.")
    @Test
    void sortBySubmittedOrder() {
        saveApplications("하지원", "김띵동", "박명지");

        assertThat(getApplications(Map.of("sort", "SUBMITTED")).getList("formApplications.name", String.class))
                .containsExactly("하지원", "김띵동", "박명지");
    }

    @DisplayName("가나다순으로 정렬하면 지원자 명단은 이름의 초성, 중성, 종성 순서대로 조회된다.")
    @Test
    void sortByName() {
        saveApplications("하지원", "김띵동", "까치", "박명지", "강하늘", "가나다", "나동아");

        assertThat(getApplications(Map.of("sort", "NAME")).getList("formApplications.name", String.class))
                .containsExactly("가나다", "강하늘", "김띵동", "까치", "나동아", "박명지", "하지원");
    }

    @DisplayName("가나다순으로 정렬할 때 이름이 같은 지원자는 먼저 지원한 순서대로 조회된다.")
    @Test
    void sortSameNameBySubmittedOrder() {
        List<Long> applicationIds = saveApplications("박명지", "김띵동", "박명지", "김띵동");

        assertThat(getApplications(Map.of("sort", "NAME")).getList("formApplications.id", Long.class))
                .containsExactly(applicationIds.get(1), applicationIds.get(3),
                        applicationIds.get(0), applicationIds.get(2));
    }

    private List<Long> saveApplications(String... names) {
        return List.of(names).stream()
                .map(name -> formApplicationRepository.save(FormApplicationFixture.create(form, name, "학과")))
                .map(FormApplication::getId)
                .toList();
    }

    private JsonPath getApplications(Map<String, String> queryParams) {
        return given().header("Authorization", "Bearer " + token)
                .queryParams(queryParams)
                .get("/server/central/my/forms/{formId}/applications", form.getId())
                .then().statusCode(200)
                .extract().jsonPath();
    }

    private String signIn() {
        return given().contentType(ContentType.JSON)
                .body(new SignInRequest(AUTH_ID, PASSWORD))
                .post("/server/auth/sign-in")
                .then().statusCode(200)
                .extract().as(SignInResponse.class).getToken();
    }
}
