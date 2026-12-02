package ddingdong.ddingdongBE.domain.form.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import ddingdong.ddingdongBE.common.exception.EmailException.NoEmailReSendTargetException;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.ClubMemberFixture;
import ddingdong.ddingdongBE.common.fixture.EmailSendHistoryFixture;
import ddingdong.ddingdongBE.common.fixture.FormApplicationFixture;
import ddingdong.ddingdongBE.common.fixture.FormEmailSendHistoryFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.TestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.clubmember.entity.ClubMember;
import ddingdong.ddingdongBE.domain.clubmember.repository.ClubMemberRepository;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.entity.FormEmailSendHistory;
import ddingdong.ddingdongBE.domain.form.entity.MemberRegisterMode;
import ddingdong.ddingdongBE.domain.form.repository.FormEmailSendHistoryRepository;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
import ddingdong.ddingdongBE.domain.form.service.dto.command.EmailResendApplicationResultCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.EmailSendApplicationResultCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendCountQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusOverviewQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusOverviewQuery.EmailSendStatusOverviewInfoQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusQuery.EmailSendStatusInfoQuery;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import ddingdong.ddingdongBE.email.entity.EmailSendStatus;
import ddingdong.ddingdongBE.email.repository.EmailSendHistoryRepository;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormApplicationRepository;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.domain.user.repository.UserRepository;
import ddingdong.ddingdongBE.email.entity.EmailSendHistory;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class FacadeCentralFormServiceImplTest extends TestContainerSupport {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private FormRepository formRepository;

    @Autowired
    private ClubMemberRepository clubMemberRepository;

    @Autowired
    private FormApplicationRepository formApplicationRepository;

    @Autowired
    private FormEmailSendHistoryRepository formEmailSendHistoryRepository;

    @Autowired
    private EmailSendHistoryRepository emailSendHistoryRepository;

    @Autowired
    private FacadeCentralFormService facadeCentralFormService;

    @MockitoBean
    private ApplicationEventPublisher applicationEventPublisher;

    @DisplayName("지원자를 동아리원 명단에 등록할 수 있다")
    @Test
    void registerFormApplication() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);
        FormApplication formApplication = FormFixture.createFormApplicationFinalPass(savedForm);
        formApplicationRepository.save(formApplication);

        // when
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.APPEND);

        // then
        Club found = clubRepository.findById(savedClub.getId()).orElse(null);
        Optional<ClubMember> registerClubMember = found.getClubMembers().stream()
                .filter(clubMember -> Objects.equals(formApplication.getName(),
                        clubMember.getName()))
                .findFirst();
        assertThat(registerClubMember).isNotEmpty();
    }

    @DisplayName("추가 방식으로 연동하면 기존 동아리원은 유지되고 최종 합격자가 추가된다.")
    @Test
    void registerFormApplicationAppend() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club club = ClubFixture.createClub(savedUser);
        ClubMember originMember = ClubMemberFixture.createClubMember(club);
        club.addClubMember(originMember);
        Club savedClub = clubRepository.save(club);

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));
        FormApplication formApplication = formApplicationRepository.save(
                FormFixture.createFormApplicationFinalPass(savedForm));

        // when
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.APPEND);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findByClubId(savedClub.getId());
        assertThat(remainingMembers)
                .extracting(ClubMember::getName)
                .containsExactlyInAnyOrder(originMember.getName(), formApplication.getName());
    }

    @DisplayName("추가 방식으로 여러 번 연동해도 이미 같은 학번의 동아리원이 있으면 중복으로 추가되지 않는다.")
    @Test
    void registerFormApplicationAppendRepeatedly() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));
        FormApplication formApplication = formApplicationRepository.save(
                FormFixture.createFormApplicationFinalPass(savedForm));

        // when
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.APPEND);
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.APPEND);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findByClubId(savedClub.getId());
        assertThat(remainingMembers)
                .extracting(ClubMember::getStudentNumber)
                .containsExactly(formApplication.getStudentNumber());
    }

    @DisplayName("같은 학번의 최종 합격 지원서가 여러 개여도 동아리원으로는 한 번만 등록된다.")
    @Test
    void registerFormApplicationWithDuplicatedStudentNumber() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));
        FormApplication formApplication = formApplicationRepository.save(
                FormFixture.createFormApplicationFinalPass(savedForm));
        formApplicationRepository.save(FormFixture.createFormApplicationFinalPass(savedForm));

        // when
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.APPEND);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findByClubId(savedClub.getId());
        assertThat(remainingMembers)
                .extracting(ClubMember::getStudentNumber)
                .containsExactly(formApplication.getStudentNumber());
    }

    @DisplayName("교체 방식으로 연동하면 기존 동아리원은 모두 삭제되고 최종 합격자만 남는다.")
    @Test
    void registerFormApplicationReplace() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club club = ClubFixture.createClub(savedUser);
        club.addClubMember(ClubMemberFixture.createClubMember(club));
        Club savedClub = clubRepository.save(club);

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));
        FormApplication formApplication = formApplicationRepository.save(
                FormFixture.createFormApplicationFinalPass(savedForm));

        // when
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.REPLACE);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findByClubId(savedClub.getId());
        assertThat(remainingMembers)
                .extracting(ClubMember::getName)
                .containsExactly(formApplication.getName());
    }

    @DisplayName("교체 방식으로 여러 번 연동해도 명단이 누적되지 않고 마지막 연동 결과만 남는다.")
    @Test
    void registerFormApplicationReplaceRepeatedly() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));
        FormApplication formApplication = formApplicationRepository.save(
                FormFixture.createFormApplicationFinalPass(savedForm));

        // when
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.REPLACE);
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.REPLACE);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findByClubId(savedClub.getId());
        assertThat(remainingMembers)
                .extracting(ClubMember::getName)
                .containsExactly(formApplication.getName());
    }

    @DisplayName("폼 이메일 전송 기록(FormEmailSendHistory) ID로 이메일 전송 현황 카운트를 조회할 수 있다")
    @Test
    void getEmailSendCountByFormEmailSendHistoryId() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        FormEmailSendHistory formEmailSendHistory = FormEmailSendHistoryFixture.createFirstPass(
                savedForm);
        FormEmailSendHistory savedFormEmailSendHistory = formEmailSendHistoryRepository.save(
                formEmailSendHistory);

        FormApplication formApplication1 = FormFixture.createFormApplicationFinalPass(savedForm);
        FormApplication formApplication2 = FormFixture.createFormApplicationFinalPass(savedForm);
        FormApplication formApplication3 = FormFixture.createFormApplicationFinalPass(savedForm);
        formApplicationRepository.save(formApplication1);
        formApplicationRepository.save(formApplication2);
        formApplicationRepository.save(formApplication3);

        EmailSendHistory successEmail1 = EmailSendHistoryFixture.deliverySuccess(
                formApplication1, savedFormEmailSendHistory);
        EmailSendHistory successEmail2 = EmailSendHistoryFixture.deliverySuccess(
                formApplication2, savedFormEmailSendHistory);
        EmailSendHistory failEmail = EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(
                formApplication3, savedFormEmailSendHistory);
        emailSendHistoryRepository.save(successEmail1);
        emailSendHistoryRepository.save(successEmail2);
        emailSendHistoryRepository.save(failEmail);

        // when
        EmailSendCountQuery result = facadeCentralFormService.getEmailSendCountByFormEmailSendHistoryId(
                savedUser, savedFormEmailSendHistory.getId());

        // then
        assertThat(result.totalCount()).isEqualTo(3);
        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.failCount()).isEqualTo(1);
    }

    @DisplayName("이메일 전송 기록이 없으면 모든 카운트가 0이다")
    @Test
    void getEmailSendCountByFormEmailSendHistoryIdWithNoEmails() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        FormEmailSendHistory formEmailSendHistory = FormEmailSendHistoryFixture.createFirstPass(
                savedForm);
        FormEmailSendHistory savedFormEmailSendHistory = formEmailSendHistoryRepository.save(
                formEmailSendHistory);

        // when
        EmailSendCountQuery result = facadeCentralFormService.getEmailSendCountByFormEmailSendHistoryId(
                savedUser, savedFormEmailSendHistory.getId());

        // then
        assertThat(result.totalCount()).isEqualTo(0);
        assertThat(result.successCount()).isEqualTo(0);
        assertThat(result.failCount()).isEqualTo(0);
    }

    @DisplayName("이메일 전송 시 FormEmailSendHistory가 생성되고 해당 ID가 반환된다")
    @Test
    void sendApplicationResultEmailCreatesFormEmailSendHistoryAndReturnsId() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        FormApplication formApplication1 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FIRST_PASS);
        FormApplication formApplication2 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FIRST_PASS);
        formApplicationRepository.save(formApplication1);
        formApplicationRepository.save(formApplication2);

        EmailSendApplicationResultCommand command = new EmailSendApplicationResultCommand(
                savedUser.getId(),
                savedForm.getId(),
                "1차 합격 안내",
                FormApplicationStatus.FIRST_PASS,
                "축하합니다. 1차 합격하셨습니다."
        );

        // when
        Long returnedHistoryId = facadeCentralFormService.sendApplicationResultEmail(command);

        // then
        assertThat(returnedHistoryId).isNotNull();

        List<FormEmailSendHistory> formEmailSendHistories = formEmailSendHistoryRepository.findAll();
        assertThat(formEmailSendHistories).hasSize(1);

        FormEmailSendHistory savedHistory = formEmailSendHistories.get(0);
        assertThat(returnedHistoryId).isEqualTo(savedHistory.getId());
        assertThat(savedHistory.getFormApplicationStatus()).isEqualTo(
                FormApplicationStatus.FIRST_PASS);
        assertThat(savedHistory.getEmailContent()).isEqualTo("축하합니다. 1차 합격하셨습니다.");
        assertThat(savedHistory.getForm().getId()).isEqualTo(savedForm.getId());
    }

    @DisplayName("이메일 전송 시 각 지원자에 대해 EmailSendHistory가 생성된다")
    @Test
    void sendApplicationResultEmailCreatesEmailSendHistoryForEachApplication() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        FormApplication formApplication1 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FIRST_PASS);
        FormApplication formApplication2 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FIRST_PASS);
        FormApplication formApplication3 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.SUBMITTED);
        formApplicationRepository.save(formApplication1);
        formApplicationRepository.save(formApplication2);
        formApplicationRepository.save(formApplication3);

        EmailSendApplicationResultCommand command = new EmailSendApplicationResultCommand(
                savedUser.getId(),
                savedForm.getId(),
                "1차 합격 안내",
                FormApplicationStatus.FIRST_PASS,
                "축하합니다. 1차 합격하셨습니다."
        );

        // when
        facadeCentralFormService.sendApplicationResultEmail(command);

        // then
        List<EmailSendHistory> emailSendHistories = emailSendHistoryRepository.findAll();
        assertThat(emailSendHistories).hasSize(2);

        FormEmailSendHistory formEmailSendHistory = formEmailSendHistoryRepository.findAll().get(0);
        assertThat(emailSendHistories)
                .allMatch(history -> history.getFormEmailSendHistory().getId()
                        .equals(formEmailSendHistory.getId()));
    }


    @DisplayName("재전송 시 기존 전송 이력의 제목/본문을 재사용해 새 FormEmailSendHistory가 생성되고 해당 ID가 반환된다")
    @Test
    void resendApplicationResultEmail_CreatesNewHistoriesBasedOnLatestHistoryAndReturnsId() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory oldHistory = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm)
        );

        FormApplication formApplication1 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
        );
        FormApplication formApplication2 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
        );
        FormApplication formApplication3 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
        );

        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.temporaryFailureWithFormEmailSendHistory(formApplication1,
                        oldHistory)
        );
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.deliverySuccess(formApplication1,
                        oldHistory)
        );

        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.temporaryFailureWithFormEmailSendHistory(formApplication2,
                        oldHistory)
        );

        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(formApplication3,
                        oldHistory)
        );

        EmailResendApplicationResultCommand command = new EmailResendApplicationResultCommand(
                savedUser.getId(),
                savedForm.getId(),
                FormApplicationStatus.FIRST_PASS
        );

        // when
        Long returnedHistoryId = facadeCentralFormService.resendApplicationResultEmail(command);

        // then
        assertThat(returnedHistoryId).isNotNull();

        List<FormEmailSendHistory> histories = formEmailSendHistoryRepository.findAll();
        assertThat(histories).hasSize(2);

        FormEmailSendHistory newHistory = histories.stream()
                .filter(h -> !h.getId().equals(oldHistory.getId()))
                .findFirst()
                .orElseThrow();

        assertThat(returnedHistoryId).isEqualTo(newHistory.getId());
        assertThat(newHistory.getForm().getId()).isEqualTo(savedForm.getId());
        assertThat(newHistory.getFormApplicationStatus()).isEqualTo(
                FormApplicationStatus.FIRST_PASS);
        assertThat(newHistory.getTitle()).isEqualTo(oldHistory.getTitle());
        assertThat(newHistory.getEmailContent()).isEqualTo(oldHistory.getEmailContent());

        List<EmailSendHistory> newBatchEmails =
                emailSendHistoryRepository.findAllByFormEmailSendHistoryId(newHistory.getId());

        assertThat(newBatchEmails).hasSize(1);

        EmailSendHistory pending = newBatchEmails.get(0);
        assertThat(pending.getStatus()).isEqualTo(EmailSendStatus.PENDING);
        assertThat(pending.getSentAt()).isNull();
        assertThat(pending.getFormApplication().getId()).isEqualTo(formApplication2.getId());
    }

    @DisplayName("재전송 대상이 없으면 NoEmailReSendTargetException이 발생하고 FormEmailSendHistory가 추가로 생성되지 않는다")
    @Test
    void resendApplicationResultEmailThrowsExceptionWhenNoTargets() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory oldHistory = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm)
        );

        FormApplication formApplication = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
        );

        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(formApplication,
                        oldHistory)
        );

        EmailResendApplicationResultCommand command = new EmailResendApplicationResultCommand(
                savedUser.getId(),
                savedForm.getId(),
                FormApplicationStatus.FIRST_PASS
        );

        // when & then
        assertThatThrownBy(() -> facadeCentralFormService.resendApplicationResultEmail(command))
                .isInstanceOf(NoEmailReSendTargetException.class)
                .hasMessage("재전송할 이메일 대상이 없습니다.");

        assertThat(formEmailSendHistoryRepository.findAll()).hasSize(1);
    }

    @DisplayName("폼 ID와 지원 결과 상태로 이메일 전송 현황을 조회할 수 있다")
    @Test
    void getEmailSendStatusByFormIdAndFormApplicationStatus() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        FormEmailSendHistory formEmailSendHistory = FormEmailSendHistoryFixture.createFirstPass(
                savedForm);
        FormEmailSendHistory savedFormEmailSendHistory = formEmailSendHistoryRepository.save(
                formEmailSendHistory);

        FormApplication formApplication1 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FIRST_PASS);
        FormApplication formApplication2 = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FIRST_PASS);
        formApplicationRepository.save(formApplication1);
        formApplicationRepository.save(formApplication2);

        EmailSendHistory successEmail = EmailSendHistoryFixture.deliverySuccess(
                formApplication1, savedFormEmailSendHistory);
        EmailSendHistory failEmail = EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(
                formApplication2, savedFormEmailSendHistory);
        emailSendHistoryRepository.save(successEmail);
        emailSendHistoryRepository.save(failEmail);

        // when
        EmailSendStatusQuery result = facadeCentralFormService.getEmailSendStatusByFormIdAndFormApplicationStatus(
                savedUser, savedForm.getId(), FormApplicationStatus.FIRST_PASS.name());

        // then
        assertThat(result.emailSendStatusInfoQueries()).hasSize(2);
    }

    @DisplayName("같은 지원자에게 여러 번 이메일을 전송한 경우, 같은 상태 내에서 가장 최신 전송 기록만 조회된다")
    @Test
    void getEmailSendStatusByFormIdAndFormApplicationStatusReturnsLatestOnly() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        FormEmailSendHistory finalPassHistory = FormEmailSendHistoryFixture.createFinalPass(
                savedForm);
        FormEmailSendHistory savedFinalPassHistory = formEmailSendHistoryRepository.save(
                finalPassHistory);

        FormApplication formApplication = FormApplicationFixture.create(savedForm,
                FormApplicationStatus.FINAL_PASS);
        formApplicationRepository.save(formApplication);

        // 같은 지원자에게 최종 합격 이메일을 2번 전송
        EmailSendHistory olderFinalPassEmail = EmailSendHistoryFixture.deliverySuccess(
                formApplication, savedFinalPassHistory);
        EmailSendHistory latestFinalPassEmail = EmailSendHistoryFixture.deliverySuccess(
                formApplication, savedFinalPassHistory);
        emailSendHistoryRepository.save(olderFinalPassEmail);
        emailSendHistoryRepository.save(latestFinalPassEmail);

        // when
        EmailSendStatusQuery result = facadeCentralFormService.getEmailSendStatusByFormIdAndFormApplicationStatus(
                savedUser, savedForm.getId(), FormApplicationStatus.FINAL_PASS.name());

        // then
        assertThat(result.emailSendStatusInfoQueries()).hasSize(1);
        EmailSendStatusInfoQuery statusInfo = result.emailSendStatusInfoQueries().get(0);
        assertThat(statusInfo.formApplicationStatus()).isEqualTo(FormApplicationStatus.FINAL_PASS);
    }

    @DisplayName("이메일 전송 기록이 없으면 빈 목록을 반환한다")
    @Test
    void getEmailSendStatusByFormIdWithNoEmails() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        Form form = FormFixture.createForm(savedClub);
        Form savedForm = formRepository.save(form);

        // when
        EmailSendStatusQuery result = facadeCentralFormService.getEmailSendStatusByFormIdAndFormApplicationStatus(
                savedUser, savedForm.getId(), FormApplicationStatus.FIRST_PASS.name());

        // then
        assertThat(result.emailSendStatusInfoQueries()).isEmpty();
    }

    @DisplayName("폼 ID로 이메일 전송 현황 Overview(4개 상태 요약)를 조회할 수 있다")
    @Test
    void getEmailSendStatusOverviewByFormId() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory firstPassEmailSendHistory =
                formEmailSendHistoryRepository.save(
                        FormEmailSendHistoryFixture.createFirstPass(savedForm)
                );

        FormApplication firstPassApplicationOne =
                formApplicationRepository.save(
                        FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
                );
        FormApplication firstPassApplicationTwo =
                formApplicationRepository.save(
                        FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
                );

        EmailSendHistory successEmailSendHistory =
                EmailSendHistoryFixture.deliverySuccess(
                        firstPassApplicationOne, firstPassEmailSendHistory
                );
        EmailSendHistory failEmailSendHistory =
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(
                        firstPassApplicationTwo, firstPassEmailSendHistory
                );

        emailSendHistoryRepository.save(successEmailSendHistory);
        emailSendHistoryRepository.save(failEmailSendHistory);

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then
        EmailSendStatusOverviewInfoQuery firstPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus()
                                == FormApplicationStatus.FIRST_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(firstPassOverview.successCount()).isEqualTo(1);
        assertThat(firstPassOverview.failCount()).isEqualTo(1);
    }

    @DisplayName("같은 상태의 이메일 발송 히스토리가 여러 개면 가장 최신 히스토리 기준으로 집계한다")
    @Test
    void usesLatestFormEmailSendHistoryPerStatus() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory olderFirstPassEmailSendHistory =
                formEmailSendHistoryRepository.save(
                        FormEmailSendHistoryFixture.createFirstPass(savedForm)
                );
        FormEmailSendHistory latestFirstPassEmailSendHistory =
                formEmailSendHistoryRepository.save(
                        FormEmailSendHistoryFixture.createFirstPass(savedForm)
                );

        FormApplication firstPassFormApplication =
                formApplicationRepository.save(
                        FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
                );

        EmailSendHistory oldFailureEmailSendHistory =
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(
                        firstPassFormApplication, olderFirstPassEmailSendHistory
                );
        emailSendHistoryRepository.save(oldFailureEmailSendHistory);

        EmailSendHistory latestSuccessEmailSendHistory =
                EmailSendHistoryFixture.deliverySuccess(
                        firstPassFormApplication, latestFirstPassEmailSendHistory
                );
        emailSendHistoryRepository.save(latestSuccessEmailSendHistory);

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then
        EmailSendStatusOverviewQuery.EmailSendStatusOverviewInfoQuery firstPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus()
                                == FormApplicationStatus.FIRST_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(firstPassOverview.successCount()).isEqualTo(1);
        assertThat(firstPassOverview.failCount()).isZero();
    }


    @DisplayName("재전송 후 overview는 가장 최신 배치만이 아닌 지원자별 누적 현황을 반영한다")
    @Test
    void overviewReflectsAccumulatedStatusAcrossAllBatchesAfterResend() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory initialBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFinalPass(savedForm));

        // 초기 발송: 3명 성공, 2명 실패
        FormApplication successApplication1 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication successApplication2 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication successApplication3 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication failApplication1 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication failApplication2 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));

        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(successApplication1, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(successApplication2, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(successApplication3, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(failApplication1, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(failApplication2, initialBatch));

        // 재전송: 실패한 2명 중 1명 성공, 1명 여전히 실패
        FormEmailSendHistory resendBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFinalPass(savedForm));

        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(failApplication1, resendBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(failApplication2, resendBatch));

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then: 재전송 배치(2건)가 아닌 전체 5명의 누적 현황으로 집계돼야 한다
        EmailSendStatusOverviewInfoQuery finalPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus() == FormApplicationStatus.FINAL_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(finalPassOverview.successCount()).isEqualTo(4); // 기존 3명 + 재전송 성공 1명
        assertThat(finalPassOverview.failCount()).isEqualTo(1);    // 재전송 후에도 실패한 1명
    }

    @DisplayName("재전송을 여러 번 반복해도 지원자별 가장 최신 상태로 집계한다")
    @Test
    void overviewReflectsLatestStatusAfterMultipleResends() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory batch1 = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm));

        FormApplication application = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS));

        // 1차: 실패
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(application, batch1));

        // 2차 재전송: 또 실패
        FormEmailSendHistory batch2 = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm));
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(application, batch2));

        // 3차 재전송: 성공
        FormEmailSendHistory batch3 = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm));
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.deliverySuccess(application, batch3));

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then: 3번째 배치(최종 성공)가 지원자의 최신 상태
        EmailSendStatusOverviewInfoQuery firstPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus() == FormApplicationStatus.FIRST_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(firstPassOverview.successCount()).isEqualTo(1);
        assertThat(firstPassOverview.failCount()).isZero();
    }

    @DisplayName("재전송 없이 아직 한 번도 이메일을 보내지 않은 status는 빈 현황을 반환한다")
    @Test
    void overviewReturnsEmptyForStatusWithNoEmailHistory() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        // FIRST_PASS만 이메일 전송, FINAL_PASS는 전송 없음
        FormEmailSendHistory firstPassBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm));
        FormApplication firstPassApplication = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS));
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.deliverySuccess(firstPassApplication, firstPassBatch));

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then
        EmailSendStatusOverviewInfoQuery finalPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus() == FormApplicationStatus.FINAL_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(finalPassOverview.successCount()).isZero();
        assertThat(finalPassOverview.failCount()).isZero();
        assertThat(finalPassOverview.lastSentAt()).isNull();
    }

    @DisplayName("FIRST_PASS 재전송이 FINAL_PASS 집계에 영향을 주지 않는다")
    @Test
    void overviewAggregatesEachStatusIndependently() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory firstPassBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm));
        FormEmailSendHistory finalPassBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFinalPass(savedForm));

        FormApplication firstPassApplication = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS));
        FormApplication finalPassApplication = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));

        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(firstPassApplication, firstPassBatch));
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.deliverySuccess(finalPassApplication, finalPassBatch));

        // FIRST_PASS 재전송 추가
        FormEmailSendHistory firstPassResendBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFirstPass(savedForm));
        emailSendHistoryRepository.save(
                EmailSendHistoryFixture.deliverySuccess(firstPassApplication, firstPassResendBatch));

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then
        EmailSendStatusOverviewInfoQuery firstPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus() == FormApplicationStatus.FIRST_PASS)
                        .findFirst()
                        .orElseThrow();
        EmailSendStatusOverviewInfoQuery finalPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus() == FormApplicationStatus.FINAL_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(firstPassOverview.successCount()).isEqualTo(1);
        assertThat(firstPassOverview.failCount()).isZero();
        assertThat(finalPassOverview.successCount()).isEqualTo(1);
        assertThat(finalPassOverview.failCount()).isZero();
    }

    @DisplayName("재전송 이메일이 아직 전송 중(PENDING)일 때 overview는 재전송 이전의 실패 횟수를 유지한다")
    @Test
    void overviewKeepsFailCountWhileResendIsInFlight() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory initialBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFinalPass(savedForm));

        // 초기 발송: 3명 성공, 2명 실패
        FormApplication successApplication1 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication successApplication2 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication successApplication3 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication failApplication1 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));
        FormApplication failApplication2 = formApplicationRepository.save(
                FormApplicationFixture.create(savedForm, FormApplicationStatus.FINAL_PASS));

        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(successApplication1, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(successApplication2, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.deliverySuccess(successApplication3, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(failApplication1, initialBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(failApplication2, initialBatch));

        // 재전송 트리거: 실패한 2명에 대해 PENDING 레코드만 생성된 상태 (SES 응답 대기 중)
        FormEmailSendHistory resendBatch = formEmailSendHistoryRepository.save(
                FormEmailSendHistoryFixture.createFinalPass(savedForm));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.pendingWithFormEmailSendHistory(failApplication1, resendBatch));
        emailSendHistoryRepository.save(EmailSendHistoryFixture.pendingWithFormEmailSendHistory(failApplication2, resendBatch));

        // when: 재전송 중에 overview API 호출
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then: PENDING은 무시되고 초기 발송 결과(성공 3, 실패 2)가 그대로 유지된다
        EmailSendStatusOverviewInfoQuery finalPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus() == FormApplicationStatus.FINAL_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(finalPassOverview.successCount()).isEqualTo(3);
        assertThat(finalPassOverview.failCount()).isEqualTo(2);
    }

    @DisplayName("같은 지원자에게 여러 번 이메일을 보낸 경우 지원자별 최신 전송 결과만 집계한다")
    @Test
    void countsLatestEmailSendHistoryPerFormApplication() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));

        FormEmailSendHistory firstPassEmailSendHistory =
                formEmailSendHistoryRepository.save(
                        FormEmailSendHistoryFixture.createFirstPass(savedForm)
                );

        FormApplication firstPassFormApplication =
                formApplicationRepository.save(
                        FormApplicationFixture.create(savedForm, FormApplicationStatus.FIRST_PASS)
                );

        EmailSendHistory olderFailureEmailSendHistory =
                EmailSendHistoryFixture.permanentFailureWithFormEmailSendHistory(
                        firstPassFormApplication, firstPassEmailSendHistory
                );
        EmailSendHistory latestSuccessEmailSendHistory =
                EmailSendHistoryFixture.deliverySuccess(
                        firstPassFormApplication, firstPassEmailSendHistory
                );

        emailSendHistoryRepository.save(olderFailureEmailSendHistory);
        emailSendHistoryRepository.save(latestSuccessEmailSendHistory);

        // when
        EmailSendStatusOverviewQuery result =
                facadeCentralFormService.getEmailSendStatusOverviewByFormId(savedUser, savedForm.getId());

        // then
        EmailSendStatusOverviewQuery.EmailSendStatusOverviewInfoQuery firstPassOverview =
                result.emailSendStatusOverviewInfoQueries().stream()
                        .filter(info -> info.formApplicationStatus()
                                == FormApplicationStatus.FIRST_PASS)
                        .findFirst()
                        .orElseThrow();

        assertThat(firstPassOverview.successCount()).isEqualTo(1);
        assertThat(firstPassOverview.failCount()).isZero();
    }

}

