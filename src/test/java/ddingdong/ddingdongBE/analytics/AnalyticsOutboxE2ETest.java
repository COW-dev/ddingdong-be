package ddingdong.ddingdongBE.analytics;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ddingdong.ddingdongBE.analytics.entity.AnalyticsOutbox;
import ddingdong.ddingdongBE.analytics.entity.DeviceIdSource;
import ddingdong.ddingdongBE.analytics.repository.AnalyticsOutboxRepository;
import ddingdong.ddingdongBE.analytics.service.dto.DeviceIdentity;
import ddingdong.ddingdongBE.analytics.support.ControllableExecutor;
import ddingdong.ddingdongBE.analytics.support.ControllableExecutor.Mode;
import ddingdong.ddingdongBE.auth.controller.dto.request.SignInRequest;
import ddingdong.ddingdongBE.auth.controller.dto.response.SignInResponse;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.FileMetaDataFixture;
import ddingdong.ddingdongBE.common.fixture.FormApplicationFixture;
import ddingdong.ddingdongBE.common.fixture.FormFieldFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.NonTxTestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.filemetadata.entity.FileStatus;
import ddingdong.ddingdongBE.domain.filemetadata.repository.FileMetaDataRepository;
import ddingdong.ddingdongBE.domain.form.entity.FieldType;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.entity.FormField;
import ddingdong.ddingdongBE.domain.form.repository.FormFieldRepository;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormAnswerRepository;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormApplicationRepository;
import ddingdong.ddingdongBE.domain.formapplication.service.FacadeUserFormApplicationService;
import ddingdong.ddingdongBE.domain.formapplication.service.FacadeCentralFormApplicationService;
import ddingdong.ddingdongBE.domain.formapplication.service.dto.command.UpdateFormApplicationStatusCommand;
import ddingdong.ddingdongBE.domain.form.service.FacadeCentralFormService;
import ddingdong.ddingdongBE.domain.form.service.dto.command.CreateFormCommand;
import ddingdong.ddingdongBE.domain.formapplication.service.dto.command.CreateFormApplicationCommand;
import ddingdong.ddingdongBE.domain.formapplication.service.dto.command.CreateFormApplicationCommand.CreateFormAnswerCommand;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.domain.user.repository.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class AnalyticsOutboxE2ETest extends NonTxTestContainerSupport {

    private static final String HEX_DEVICE_ID = "0123456789abcdefABCDEF0123456789";
    private static final String UUID_DEVICE_ID = "018F6B1C-7a2b-4c3d-8e4f-0123456789ab";
    private static final List<String> PERSONAL_VALUES = List.of(
            "가짜이름", "60999999", "fake-secret@example.com", "010-9876-5432", "비밀답변내용", "가짜학과");

    @LocalServerPort
    private int port;

    @TestBean(name = "analyticsOutboxExecutor")
    private Executor analyticsOutboxExecutor;

    @MockitoSpyBean
    private AnalyticsOutboxRepository analyticsOutboxRepository;

    @Autowired
    private FacadeUserFormApplicationService facadeUserFormApplicationService;
    @Autowired
    private FacadeCentralFormApplicationService facadeCentralFormApplicationService;
    @Autowired
    private FacadeCentralFormService facadeCentralFormService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ClubRepository clubRepository;
    @Autowired
    private FormRepository formRepository;
    @Autowired
    private FormFieldRepository formFieldRepository;
    @Autowired
    private FormApplicationRepository formApplicationRepository;
    @Autowired
    private FormAnswerRepository formAnswerRepository;
    @Autowired
    private FileMetaDataRepository fileMetaDataRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private ControllableExecutor controllableExecutor;
    private User clubUser;
    private Club club;
    private Form form;
    private FormField textField;

    static Executor analyticsOutboxExecutor() {
        return new ControllableExecutor();
    }

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        controllableExecutor = (ControllableExecutor) analyticsOutboxExecutor;
        controllableExecutor.reset(Mode.IMMEDIATE);
        clubUser = userRepository.save(UserFixture.createClubUser(passwordEncoder.encode("1234")));
        // 계정 ID와 동아리 ID가 우연히 같아 잘못된 식별자를 놓치지 않도록 동아리 ID를 어긋나게 한다.
        clubRepository.save(ClubFixture.createClub("다른 동아리"));
        club = clubRepository.save(ClubFixture.createClub(clubUser));
        form = formRepository.save(
                FormFixture.createForm(club, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));
        textField = formFieldRepository.save(FormFieldFixture.create(form, FieldType.TEXT));
    }

    @AfterEach
    void resetExecutor() {
        controllableExecutor.reset(Mode.IMMEDIATE);
    }

    @DisplayName("첨부파일이 있는 지원서를 제출하면 첨부 연결까지 커밋되고 제출 이벤트가 한 행 남는다.")
    @Test
    void recordFormSubmitted() {
        FormField fileField = formFieldRepository.save(FormFieldFixture.create(form, FieldType.FILE));
        UUID fileId = UUID.randomUUID();
        fileMetaDataRepository.save(
                FileMetaDataFixture.createFileMetaDataWithFileStatus(fileId, FileStatus.PENDING));

        given().contentType(ContentType.JSON).header("X-Device-Id", HEX_DEVICE_ID)
                .body(submitBody(List.of(
                        Map.of("fieldId", textField.getId(), "value", List.of("답변")),
                        Map.of("fieldId", fileField.getId(), "value", List.of(fileId.toString())))))
                .post("/server/forms/{formId}/applications", form.getId())
                .then().statusCode(201);

        AnalyticsOutbox outbox = getOnlyOutbox();
        assertThat(outbox.getEventName()).isEqualTo("form_submitted");
        assertThat(outbox.getDeviceId()).isEqualTo(HEX_DEVICE_ID);
        assertThat(outbox.getUserId()).isNull();
        assertProperties(outbox, Map.of("form_id", form.getId(), "club_id", club.getId(), "device_id_source", "client"));
        assertThat(formAnswerRepository.count()).isEqualTo(2);
        assertThat(fileMetaDataRepository.findById(fileId).orElseThrow().isCoupled()).isTrue();
    }

    @DisplayName("동아리가 없는 폼에 제출해도 성공하고 동아리 ID 없이 이벤트가 남는다.")
    @Test
    void recordFormSubmittedWithoutClub() {
        form = formRepository.save(
                FormFixture.createForm(null, LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));

        submit(given().header("X-Device-Id", HEX_DEVICE_ID)).then().statusCode(201);

        assertProperties(getOnlyOutbox(), Map.of("form_id", form.getId(), "device_id_source", "client"));
    }

    @DisplayName("제출 이벤트의 동아리 ID를 얻기 위해 동아리를 추가로 조회하지 않는다.")
    @Test
    void readClubIdWithoutLoadingClub() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            submit(given()).then().statusCode(201);

            assertThat(statistics.getEntityStatistics(Form.class.getName()).getLoadCount()).isPositive();
            assertThat(statistics.getEntityStatistics(Club.class.getName()).getLoadCount()).isZero();
            assertThat(statistics.getEntityStatistics(Club.class.getName()).getFetchCount()).isZero();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @DisplayName("폼을 생성하면 동아리 계정 식별자로 폼 생성 이벤트가 한 행 남는다.")
    @Test
    void recordFormCreated() {
        createForm(LocalDate.now().plusMonths(1)).then().statusCode(201);

        Form createdForm = formRepository.findAll().stream()
                .filter(savedForm -> !savedForm.getId().equals(form.getId())).findFirst().orElseThrow();
        AnalyticsOutbox outbox = getOnlyOutbox();
        assertThat(outbox.getEventName()).isEqualTo("form_created");
        assertClubActor(outbox);
        assertProperties(outbox, Map.of("form_id", createdForm.getId()));
    }

    @DisplayName("여러 지원서를 합불 처리하면 요청당 이벤트가 한 행만 남고 바뀐 지원서 수가 기록된다.")
    @Test
    void recordApplicantResultSet() {
        FormApplication first = saveApplication(FormApplicationStatus.SUBMITTED);
        FormApplication second = saveApplication(FormApplicationStatus.SUBMITTED);

        updateStatus(clubToken(), List.of(first.getId(), second.getId()), "FIRST_PASS").then().statusCode(204);

        AnalyticsOutbox outbox = getOnlyOutbox();
        assertThat(outbox.getEventName()).isEqualTo("applicant_result_set");
        assertClubActor(outbox);
        assertProperties(outbox, Map.of("form_id", form.getId(), "status", "FIRST_PASS", "changed_count", 2));
        assertThat(formApplicationRepository.findAll()).extracting(FormApplication::getStatus)
                .containsOnly(FormApplicationStatus.FIRST_PASS);
    }

    @DisplayName("중복된 지원서 ID와 이미 같은 상태인 지원서는 변경 건수에 더하지 않는다.")
    @Test
    void excludeDuplicatedAndUnchangedFromChangedCount() {
        FormApplication changed = saveApplication(FormApplicationStatus.SUBMITTED);
        FormApplication unchanged = saveApplication(FormApplicationStatus.FIRST_PASS);

        updateStatus(clubToken(), List.of(changed.getId(), changed.getId(), unchanged.getId(), 999999L), "FIRST_PASS")
                .then().statusCode(204);

        assertProperties(getOnlyOutbox(),
                Map.of("form_id", form.getId(), "status", "FIRST_PASS", "changed_count", 1));
    }

    @DisplayName("상태가 바뀐 지원서가 없어도 성공한 합불 요청은 변경 건수 0으로 한 행 남는다.")
    @Test
    void recordZeroChangedCount() {
        FormApplication unchanged = saveApplication(FormApplicationStatus.FIRST_PASS);

        updateStatus(clubToken(), List.of(unchanged.getId()), "FIRST_PASS").then().statusCode(204);

        assertProperties(getOnlyOutbox(),
                Map.of("form_id", form.getId(), "status", "FIRST_PASS", "changed_count", 0));
    }

    @DisplayName("동아리가 없는 관리자의 합불 요청은 기존처럼 성공하고 이벤트만 남지 않는다.")
    @Test
    void skipEventWhenActorHasNoClub() {
        userRepository.save(UserFixture.createAdminUser(passwordEncoder.encode("1234")));
        FormApplication application = saveApplication(FormApplicationStatus.SUBMITTED);

        updateStatus(signIn("admin123"), List.of(application.getId()), "FINAL_PASS").then().statusCode(204);

        assertThat(formApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(FormApplicationStatus.FINAL_PASS);
        assertThat(countOutbox()).isZero();
    }

    @DisplayName("존재하지 않는 합불 상태를 보내면 기존 실패 응답을 유지하고 이벤트를 남기지 않는다.")
    @Test
    void keepInvalidStatusFailure() {
        FormApplication application = saveApplication(FormApplicationStatus.SUBMITTED);

        updateStatus(clubToken(), List.of(application.getId()), "UNKNOWN").then().statusCode(400);

        assertThat(countOutbox()).isZero();
        assertThat(controllableExecutor.getSubmittedCount()).isZero();
    }

    @DisplayName("모집 기간이 지난 폼에 제출하면 기존 실패 응답을 유지하고 이벤트를 남기지 않는다.")
    @Test
    void keepFormPeriodFailure() {
        form = formRepository.save(
                FormFixture.createForm(club, LocalDate.now().minusDays(10), LocalDate.now().minusDays(5)));

        submit(given()).then().statusCode(400);

        assertThat(formApplicationRepository.count()).isZero();
        assertThat(countOutbox()).isZero();
    }

    @DisplayName("기간이 겹치는 폼을 생성하면 기존 실패 응답을 유지하고 이벤트를 남기지 않는다.")
    @Test
    void keepOverlapFormFailure() {
        createForm(LocalDate.now()).then().statusCode(400);

        assertThat(formRepository.count()).isEqualTo(1);
        assertThat(countOutbox()).isZero();
    }

    @DisplayName("유효한 기기 ID 헤더는 원문 그대로 저장된다.")
    @ParameterizedTest
    @ValueSource(strings = {HEX_DEVICE_ID, UUID_DEVICE_ID})
    void keepValidDeviceIdHeader(String deviceId) {
        submit(given().header("X-Device-Id", deviceId)).then().statusCode(201);

        AnalyticsOutbox outbox = getOnlyOutbox();
        assertThat(outbox.getDeviceId()).isEqualTo(deviceId);
        assertProperties(outbox, Map.of("form_id", form.getId(), "club_id", club.getId(), "device_id_source", "client"));
    }

    static Stream<List<String>> invalidDeviceIdHeaders() {
        return Stream.of(
                List.of(),
                List.of(""),
                List.of("   "),
                List.of("not-a-device-id"),
                List.of(HEX_DEVICE_ID + "0"),
                List.of(HEX_DEVICE_ID + ","),
                List.of(HEX_DEVICE_ID, HEX_DEVICE_ID),
                List.of(HEX_DEVICE_ID, UUID_DEVICE_ID),
                List.of(HEX_DEVICE_ID + "," + UUID_DEVICE_ID),
                List.of("0".repeat(32)),
                List.of("00000000-0000-0000-0000-000000000000"));
    }

    @DisplayName("기기 ID 헤더가 없거나 무효하거나 중복이어도 제출은 성공하고 서버 UUID로 대체된다.")
    @ParameterizedTest
    @MethodSource("invalidDeviceIdHeaders")
    void replaceInvalidDeviceIdHeader(List<String> deviceIds) {
        RequestSpecification request = given();
        for (String deviceId : deviceIds) {
            request = request.header("X-Device-Id", deviceId);
        }

        submit(request).then().statusCode(201);

        AnalyticsOutbox outbox = getOnlyOutbox();
        assertThat(UUID.fromString(outbox.getDeviceId())).hasToString(outbox.getDeviceId());
        assertThat(deviceIds).doesNotContain(outbox.getDeviceId());
        assertProperties(outbox, Map.of("form_id", form.getId(), "club_id", club.getId(), "device_id_source", "server"));
    }

    @DisplayName("기기 ID가 대체된 이벤트들은 서로 다른 UUID를 가진다.")
    @Test
    void createDistinctReplacementDeviceIds() {
        submit(given()).then().statusCode(201);
        submit(given()).then().statusCode(201);

        assertThat(analyticsOutboxRepository.findAll()).hasSize(2)
                .extracting(AnalyticsOutbox::getDeviceId).doesNotHaveDuplicates();
    }

    @DisplayName("익명 댓글 헤더는 분석 기기 ID로 쓰이지 않는다.")
    @Test
    void ignoreAnonymousUuidHeader() {
        submit(given().header("X-Anonymous-UUID", UUID_DEVICE_ID)).then().statusCode(201);

        assertThat(getOnlyOutbox().getDeviceId()).isNotEqualToIgnoringCase(UUID_DEVICE_ID);
    }

    @DisplayName("응답은 기록 완료를 기다리지 않으며 나중에 저장돼도 원래 업무 발생 시각과 초기값을 가진다.")
    @Test
    void preserveOccurredAtWithoutWaitingForWorker() {
        controllableExecutor.reset(Mode.HOLD);
        Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        submit(given()).then().statusCode(201);

        Instant after = Instant.now();
        assertThat(countOutbox()).isZero();
        assertThat(formApplicationRepository.count()).isEqualTo(1);

        controllableExecutor.runHeldTasksOnWorkerThread();

        AnalyticsOutbox outbox = getOnlyOutbox();
        assertThat(outbox.getId()).isNotNull();
        assertThat(outbox.getOccurredAt().toInstant(ZoneOffset.UTC)).isBetween(before, after);
        assertThat(outbox.getOccurredAt()).isEqualTo(outbox.getOccurredAt().truncatedTo(ChronoUnit.MILLIS));
        assertThat(outbox.getDeliveryStatus().name()).isEqualTo("PENDING");
        assertThat(outbox.getAttemptCount()).isZero();
        assertThat(outbox.getNextAttemptAt()).isEqualTo(outbox.getOccurredAt());
        assertThat(outbox.getFirstAttemptedAt()).isNull();
        assertThat(outbox.getLastErrorCode()).isNull();
        assertThat(outbox.getSentAt()).isNull();
    }

    @DisplayName("업무 커밋 전에는 기록 작업이 제출되지 않고 커밋된 뒤에 제출된다.")
    @Test
    void submitOnlyAfterCommit() {
        AtomicInteger submittedCountBeforeCommit = new AtomicInteger(-1);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            facadeUserFormApplicationService.createFormApplication(submitCommand());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                // 모든 beforeCommit 콜백이 끝난 뒤, 실제 커밋 직전에 호출된다.
                @Override
                public void beforeCompletion() {
                    submittedCountBeforeCommit.set(controllableExecutor.getSubmittedCount());
                }
            });
        });

        assertThat(submittedCountBeforeCommit).hasValue(0);
        assertThat(controllableExecutor.getSubmittedCount()).isEqualTo(1);
        assertThat(countOutbox()).isEqualTo(1);
    }

    @DisplayName("제출 이벤트를 준비한 뒤 업무가 롤백되면 지원서와 이벤트가 모두 남지 않는다.")
    @Test
    void leaveNothingWhenSubmissionRollsBack() {
        executeAndRollback(() -> facadeUserFormApplicationService.createFormApplication(submitCommand()));

        assertThat(formApplicationRepository.count()).isZero();
        assertThat(formAnswerRepository.count()).isZero();
        assertNothingRecorded();
    }

    @DisplayName("폼 생성 이벤트를 준비한 뒤 업무가 롤백되면 폼과 이벤트가 모두 남지 않는다.")
    @Test
    void leaveNothingWhenFormCreationRollsBack() {
        executeAndRollback(() -> facadeCentralFormService.createForm(CreateFormCommand.builder()
                .user(clubUser).title("폼").description("설명")
                .startDate(LocalDate.now().plusMonths(1)).endDate(LocalDate.now().plusMonths(1))
                .hasInterview(false).sections(List.of("공통")).formFieldCommands(List.of())
                .build()));

        assertThat(formRepository.count()).isEqualTo(1);
        assertNothingRecorded();
    }

    @DisplayName("합불 이벤트를 준비한 뒤 업무가 롤백되면 상태 변경과 이벤트가 모두 남지 않는다.")
    @Test
    void leaveNothingWhenResultRollsBack() {
        FormApplication application = saveApplication(FormApplicationStatus.SUBMITTED);

        executeAndRollback(() -> facadeCentralFormApplicationService.updateStatus(
                UpdateFormApplicationStatusCommand.builder()
                        .formId(form.getId()).applicationIds(List.of(application.getId()))
                        .status(FormApplicationStatus.FIRST_PASS).user(clubUser).actorClubId(club.getId())
                        .build()));

        assertThat(formApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(FormApplicationStatus.SUBMITTED);
        assertNothingRecorded();
    }

    @DisplayName("기록 실행기가 작업을 거절해도 제출은 성공하고 개인정보 없이 로그만 남는다.")
    @Test
    void submitSucceedsWhenExecutorRejects(CapturedOutput output) {
        controllableExecutor.reset(Mode.REJECT);

        submit(given()).then().statusCode(201);

        assertSubmissionCommittedWithoutOutbox();
        assertThat(controllableExecutor.getSubmittedCount()).isEqualTo(1);
        assertFailureLogWithoutPersonalValues(output, "stage=SUBMIT", "code=EXECUTOR_REJECTED");
    }

    @DisplayName("저장 예외 메시지에 개인정보가 있어도 제출은 성공하고 로그에 노출되지 않는다.")
    @Test
    void submitSucceedsWhenSaveFails(CapturedOutput output) {
        doThrow(new DataIntegrityViolationException(String.join(",", PERSONAL_VALUES)))
                .when(analyticsOutboxRepository).save(any());

        submit(given()).then().statusCode(201);

        assertSubmissionCommittedWithoutOutbox();
        assertFailureLogWithoutPersonalValues(output, "stage=RECORD", "code=OUTBOX_WRITE_FAILED");
    }

    @DisplayName("outbox 테이블에 실제로 쓸 수 없어도 제출은 성공하고 업무 데이터가 유지된다.")
    @Test
    void submitSucceedsWhenDatabaseWriteFails(CapturedOutput output) {
        jdbcTemplate.execute("RENAME TABLE analytics_outbox TO analytics_outbox_unavailable");
        try {
            submit(given()).then().statusCode(201);
        } finally {
            jdbcTemplate.execute("RENAME TABLE analytics_outbox_unavailable TO analytics_outbox");
        }

        assertSubmissionCommittedWithoutOutbox();
        assertFailureLogWithoutPersonalValues(output, "stage=RECORD", "code=OUTBOX_WRITE_FAILED");
    }

    @DisplayName("기록 트랜잭션의 커밋이 실패해도 제출은 성공하고 이벤트만 롤백된다.")
    @Test
    void submitSucceedsWhenOutboxCommitFails(CapturedOutput output) {
        doAnswer(invocation -> {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCommit(boolean readOnly) {
                    throw new IllegalStateException(String.join(",", PERSONAL_VALUES));
                }
            });
            return invocation.callRealMethod();
        }).when(analyticsOutboxRepository).save(any());

        submit(given()).then().statusCode(201);

        assertSubmissionCommittedWithoutOutbox();
        assertFailureLogWithoutPersonalValues(output, "stage=RECORD", "code=OUTBOX_WRITE_FAILED");
    }

    @DisplayName("저장된 제출 이벤트에는 지원자의 개인정보와 답변이 포함되지 않는다.")
    @Test
    void storeNoPersonalValues() {
        submit(given()).then().statusCode(201);

        Map<String, Object> row = jdbcTemplate.queryForMap("""
                SELECT event_name, user_id, device_id, CAST(properties AS CHAR) AS properties, last_error_code
                FROM analytics_outbox
                """);
        assertThat(row.toString()).doesNotContain(PERSONAL_VALUES);
    }

    private io.restassured.response.Response submit(RequestSpecification request) {
        return request.contentType(ContentType.JSON)
                .body(submitBody(List.of(Map.of("fieldId", textField.getId(), "value", List.of("비밀답변내용")))))
                .post("/server/forms/{formId}/applications", form.getId());
    }

    private Map<String, Object> submitBody(List<Map<String, Object>> formAnswers) {
        return Map.of("name", "가짜이름", "studentNumber", "60999999", "department", "가짜학과",
                "email", "fake-secret@example.com", "phoneNumber", "010-9876-5432", "formAnswers", formAnswers);
    }

    private CreateFormApplicationCommand submitCommand() {
        return CreateFormApplicationCommand.builder()
                .formId(form.getId()).name("가짜이름").studentNumber("60999999").department("가짜학과")
                .email("fake-secret@example.com").phoneNumber("010-9876-5432")
                .status(FormApplicationStatus.SUBMITTED)
                .formAnswerCommands(List.of(new CreateFormAnswerCommand(textField.getId(), List.of("비밀답변내용"))))
                .deviceIdentity(new DeviceIdentity(HEX_DEVICE_ID, DeviceIdSource.CLIENT))
                .build();
    }

    private io.restassured.response.Response createForm(LocalDate date) {
        return given().contentType(ContentType.JSON).header("Authorization", "Bearer " + clubToken())
                .body(Map.of("title", "새 폼", "description", "설명", "startDate", date.toString(),
                        "endDate", date.toString(), "hasInterview", false, "sections", List.of("공통"),
                        "formFields", List.of(Map.of("question", "질문", "type", "TEXT", "options", List.of(),
                                "required", true, "order", 1, "section", "공통"))))
                .post("/server/central/my/forms");
    }

    private io.restassured.response.Response updateStatus(String token, List<Long> applicationIds, String status) {
        return given().contentType(ContentType.JSON).header("Authorization", "Bearer " + token)
                .body(Map.of("applicationIds", applicationIds, "status", status))
                .patch("/server/central/my/forms/{formId}/applications", form.getId());
    }

    private FormApplication saveApplication(FormApplicationStatus status) {
        return formApplicationRepository.save(FormApplicationFixture.create(form, status));
    }

    private String clubToken() {
        return signIn("club123");
    }

    private String signIn(String authId) {
        return given().contentType(ContentType.JSON).body(new SignInRequest(authId, "1234"))
                .post("/server/auth/sign-in")
                .then().statusCode(200).extract().as(SignInResponse.class).getToken();
    }

    private void executeAndRollback(Runnable work) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            work.run();
            status.flush();
            status.setRollbackOnly();
        });
    }

    private void assertNothingRecorded() {
        assertThat(controllableExecutor.getSubmittedCount()).isZero();
        assertThat(countOutbox()).isZero();
    }

    private void assertSubmissionCommittedWithoutOutbox() {
        assertThat(formApplicationRepository.count()).isEqualTo(1);
        assertThat(formAnswerRepository.count()).isEqualTo(1);
        assertThat(countOutbox()).isZero();
    }

    private void assertFailureLogWithoutPersonalValues(CapturedOutput output, String stage, String code) {
        assertThat(Arrays.stream(output.getAll().split("\n")))
                .filteredOn(line -> line.contains("분석 이벤트 처리 실패"))
                .singleElement().asString().contains(stage, "event=form_submitted", code);
        assertThat(output.getAll()).doesNotContain(PERSONAL_VALUES);
    }

    private void assertClubActor(AnalyticsOutbox outbox) {
        assertThat(club.getId()).isNotEqualTo(clubUser.getId());
        assertThat(outbox.getUserId()).isEqualTo("club-" + club.getId());
        assertThat(outbox.getDeviceId()).isNull();
    }

    private void assertProperties(AnalyticsOutbox outbox, Map<String, Object> expected) {
        try {
            JsonNode actual = objectMapper.readTree(outbox.getProperties());
            assertThat(actual).isEqualTo(objectMapper.readTree(objectMapper.writeValueAsString(expected)));
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new AssertionError(exception);
        }
    }

    private AnalyticsOutbox getOnlyOutbox() {
        List<AnalyticsOutbox> outboxes = analyticsOutboxRepository.findAll();
        assertThat(outboxes).hasSize(1);
        return outboxes.get(0);
    }

    private long countOutbox() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM analytics_outbox", Long.class);
    }
}
