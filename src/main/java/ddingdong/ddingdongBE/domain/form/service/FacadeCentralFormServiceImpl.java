package ddingdong.ddingdongBE.domain.form.service;

import ddingdong.ddingdongBE.analytics.service.AnalyticsEventPublisher;
import ddingdong.ddingdongBE.common.exception.EmailException.InvalidFormApplicationStatusQueryException;
import ddingdong.ddingdongBE.common.exception.EmailException.NoEmailReSendTargetException;
import ddingdong.ddingdongBE.common.exception.EmailException.NoEmailSendTargetException;
import ddingdong.ddingdongBE.common.exception.FormException.InvalidFieldTypeException;
import ddingdong.ddingdongBE.common.exception.FormException.InvalidFormEndDateException;
import ddingdong.ddingdongBE.common.exception.FormException.NonHaveFormAuthority;
import ddingdong.ddingdongBE.common.exception.FormException.OverlapFormPeriodException;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.service.ClubService;
import ddingdong.ddingdongBE.domain.clubmember.entity.ClubMember;
import ddingdong.ddingdongBE.domain.clubmember.service.ClubMemberService;
import ddingdong.ddingdongBE.domain.filemetadata.entity.FileMetaData;
import ddingdong.ddingdongBE.domain.filemetadata.service.FileMetaDataService;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.entity.FormEmailSendHistory;
import ddingdong.ddingdongBE.domain.form.entity.FormField;
import ddingdong.ddingdongBE.domain.form.entity.FormResultSendingEmailInfo;
import ddingdong.ddingdongBE.domain.form.entity.Forms;
import ddingdong.ddingdongBE.domain.form.entity.MemberRegisterMode;
import ddingdong.ddingdongBE.domain.form.service.dto.command.CreateFormCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.CreateFormCommand.CreateFormFieldCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.EmailResendApplicationResultCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.EmailSendApplicationResultCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.UpdateFormCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.UpdateFormCommand.UpdateFormFieldCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.UpdateFormEndDateCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendCountQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusOverviewQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusOverviewQuery.EmailSendStatusOverviewInfoQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormListQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormStatisticsQuery.ApplicantStatisticQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormStatisticsQuery.DepartmentStatisticQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormStatisticsQuery.FieldStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.MultipleFieldStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.MultipleFieldStatisticsQuery.OptionStatisticQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.SingleFieldStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.SingleFieldStatisticsQuery.SingleStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.event.SendFormResultEvent;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import ddingdong.ddingdongBE.domain.formapplication.service.FormAnswerService;
import ddingdong.ddingdongBE.domain.formapplication.service.FormApplicationService;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.email.entity.EmailContent;
import ddingdong.ddingdongBE.email.entity.EmailSendHistories;
import ddingdong.ddingdongBE.email.entity.EmailSendHistory;
import ddingdong.ddingdongBE.email.entity.EmailSendStatus;
import ddingdong.ddingdongBE.email.service.EmailSendHistoryService;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class FacadeCentralFormServiceImpl implements FacadeCentralFormService {

    private final FormService formService;
    private final FormFieldService formFieldService;
    private final ClubService clubService;
    private final FormStatisticService formStatisticService;
    private final FormApplicationService formApplicationService;
    private final FormAnswerService formAnswerService;
    private final FileMetaDataService fileMetaDataService;
    private final ClubMemberService clubMemberService;
    private final EmailSendHistoryService emailSendHistoryService;
    private final FormEmailSendHistoryService formEmailSendHistoryService;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final AnalyticsEventPublisher analyticsEventPublisher;

    @Transactional
    @Override
    public void createForm(CreateFormCommand createFormCommand) {
        Club club = clubService.getByUserId(createFormCommand.user().getId());
        validateDuplicationDate(club, createFormCommand.startDate(), createFormCommand.endDate());

        Form form = createFormCommand.toEntity(club);
        Form savedForm = formService.create(form);
        List<FormField> formFields = toCreateFormFields(savedForm,
                createFormCommand.formFieldCommands());
        formFieldService.createAll(formFields);

        analyticsEventPublisher.publishFormCreated(club.getId(), savedForm.getId());
    }

    @Transactional
    @Override
    @Caching(evict = {
            @CacheEvict(value = "formsCache", key = "'form_' + #root.args[0].formId() + '_*'", allEntries = true),
            @CacheEvict(value = "formSectionsCache", key = "'form_' + #root.args[0].formId() + '_formSection'"),
            @CacheEvict(value = "clubsCache", allEntries = true)
    })
    public void updateForm(UpdateFormCommand command) {
        Club club = clubService.getByUserId(command.user().getId());
        validateDuplicationDateExcludingSelf(club, command.startDate(), command.endDate(),
                command.formId());

        Form originform = formService.getById(command.formId());
        validateEqualsClub(club, originform);
        Form updateForm = command.toEntity();
        originform.update(updateForm);

        List<FormField> updatedFormFields = toUpdateFormFields(originform,
                command.formFieldCommands());
        originform.updateFormFields(updatedFormFields);
    }

    @Transactional
    @Override
    public void deleteForm(Long formId, User user) {
        Club club = clubService.getByUserId(user.getId());
        Form form = formService.getById(formId);
        validateEqualsClub(club, form);
        List<FileMetaData> fileMetaDatas = formAnswerService.getAllFileByForm(form);
        fileMetaDataService.updateStatusToDelete(fileMetaDatas);
        formService.delete(form); //테이블 생성 시 외래 키에 cascade 설정하여 formField 삭제도 자동으로 됨.
    }

    @Override
    public List<FormListQuery> getAllMyForm(User user) {
        Club club = clubService.getByUserId(user.getId());
        Forms forms = formService.getAllByClub(club);
        return forms.getForms().stream()
                .map(FormListQuery::from)
                .toList();
    }

    @Override
    public FormQuery getForm(Long formId) {
        Form form = formService.getById(formId);
        List<FormField> formFields = formFieldService.findAllByForm(form);
        return FormQuery.of(form, formFields);
    }

    @Override
    public FormStatisticsQuery getStatisticsByForm(User user, Long formId) {
        Club club = clubService.getByUserId(user.getId());
        Form form = formService.getById(formId);
        validateEqualsClub(club, form);
        int totalCount = formStatisticService.getTotalApplicationCountByForm(form);
        List<DepartmentStatisticQuery> departmentStatisticQueries = formStatisticService.createDepartmentStatistics(
                totalCount, form);
        List<ApplicantStatisticQuery> applicantStatisticQueries = formStatisticService.createApplicationStatistics(
                club, form);
        FieldStatisticsQuery fieldStatisticsQuery = formStatisticService.createFieldStatisticsByForm(
                form);

        return new FormStatisticsQuery(totalCount, departmentStatisticQueries,
                applicantStatisticQueries, fieldStatisticsQuery);
    }

    @Override
    public MultipleFieldStatisticsQuery getMultipleFieldStatistics(User user, Long fieldId) {
        FormField formField = formFieldService.getById(fieldId);
        validateEqualsClub(clubService.getByUserId(user.getId()), formField.getForm());
        if (!formField.isMultipleChoice()) {
            throw new InvalidFieldTypeException();
        }
        String type = formField.getFieldType().name();
        List<OptionStatisticQuery> optionStatisticQueries = formStatisticService.createOptionStatistics(
                formField);
        return new MultipleFieldStatisticsQuery(type, optionStatisticQueries);
    }

    @Override
    @Transactional
    public void registerApplicantAsMember(Long userId, Long formId, MemberRegisterMode mode) {
        Club club = clubService.getByUserId(userId);
        Form form = formService.getById(formId);
        validateEqualsClub(club, form);

        if (mode.isReplace()) {
            List<ClubMember> originClubMembers = List.copyOf(club.getClubMembers());
            club.removeAll(originClubMembers);
            clubMemberService.deleteAll(originClubMembers);
        }

        Set<String> registeredStudentNumbers = club.getClubMembers().stream()
                .map(ClubMember::getStudentNumber)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<FormApplication> finalPassedFormApplications = formApplicationService.getAllFinalPassedByFormId(
                formId);
        List<ClubMember> newClubMembers = distinctByStudentNumber(finalPassedFormApplications).stream()
                .filter(formApplication -> !registeredStudentNumbers.contains(formApplication.getStudentNumber()))
                .map(ClubMember::createFromFormApplication)
                .toList();
        club.addClubMembers(newClubMembers);
        clubMemberService.saveAll(newClubMembers);
    }

    @Override
    public SingleFieldStatisticsQuery getTextFieldStatistics(User user, Long fieldId) {
        FormField formField = formFieldService.getById(fieldId);
        validateEqualsClub(clubService.getByUserId(user.getId()), formField.getForm());
        if (!formField.isTextType()) {
            throw new InvalidFieldTypeException();
        }
        String type = formField.getFieldType().name();
        if (formField.isFile()) {
            List<SingleStatisticsQuery> textStatisticsQueries = formStatisticService.createFileStatistics(
                    formField);
            return new SingleFieldStatisticsQuery(type, textStatisticsQueries);
        }
        List<SingleStatisticsQuery> textStatisticsQueries = formStatisticService.createTextStatistics(
                formField);
        return new SingleFieldStatisticsQuery(type, textStatisticsQueries);
    }

    @Transactional
    @Override
    public Long sendApplicationResultEmail(EmailSendApplicationResultCommand command) {
        Club club = clubService.getByUserId(command.userId());
        Form form = formService.getById(command.formId());
        validateEqualsClub(club, form);

        List<FormApplication> formApplications = formApplicationService.getAllByFormIdAndFormApplicationStatus(
                command.formId(),
                command.target()
        );

        if (formApplications.isEmpty()) {
            throw new NoEmailSendTargetException();
        }

        EmailContent emailContent = EmailContent.of(command.title(), command.message(), club);
        FormEmailSendHistory formEmailSendHistory = formEmailSendHistoryService.create(
                form,
                command.title(),
                command.target(),
                command.message());

        List<FormResultSendingEmailInfo> formResultSendingEmailInfos = createPendingEmailInfos(
                formApplications, formEmailSendHistory, emailContent);

        applicationEventPublisher.publishEvent(
                new SendFormResultEvent(formResultSendingEmailInfos));

        return formEmailSendHistory.getId();
    }

    @Transactional
    @Override
    public void updateFormEndDate(UpdateFormEndDateCommand command) {
        Club club = clubService.getByUserId(command.user().getId());
        Form form = formService.getById(command.formId());
        validateEqualsClub(club, form);
        validateEndDate(form.getStartDate(), command.endDate());
        validateDuplicationDateExcludingSelf(club, form.getStartDate(), command.endDate(),
                command.formId());
        form.updateEndDate(command.endDate());
    }

    @Override
    public EmailSendCountQuery getEmailSendCountByFormEmailSendHistoryId(User user,
            Long formEmailSendHistoryId) {
        FormEmailSendHistory formEmailSendHistory = formEmailSendHistoryService.getById(
                formEmailSendHistoryId);
        validateEqualsClub(clubService.getByUserId(user.getId()), formEmailSendHistory.getForm());
        EmailSendHistories emailSendHistories = emailSendHistoryService.getAllByFormEmailSendHistoryId(
                formEmailSendHistory.getId());

        return new EmailSendCountQuery(
                emailSendHistories.getTotalCount(),
                emailSendHistories.getSuccessCount(),
                emailSendHistories.getFailCount()
        );
    }

    @Override
    public EmailSendStatusQuery getEmailSendStatusByFormIdAndFormApplicationStatus(User user,
            Long formId, String status) {
        validateEqualsClub(clubService.getByUserId(user.getId()), formService.getById(formId));
        FormApplicationStatus formApplicationStatus = FormApplicationStatus.findStatus(status);

        if (formApplicationStatus == FormApplicationStatus.SUBMITTED) {
            throw new InvalidFormApplicationStatusQueryException();
        }

        List<FormEmailSendHistory> formEmailSendHistories = formEmailSendHistoryService.getAllByFormIdAndFormApplicationStatus(
                formId, formApplicationStatus);
        List<Long> formEmailSendHistoryIds = formEmailSendHistories.stream()
                .map(FormEmailSendHistory::getId)
                .toList();
        EmailSendHistories emailSendHistories = emailSendHistoryService.getAllByFormEmailSendHistoryIds(
                formEmailSendHistoryIds);
        EmailSendHistories latestEmailSendHistories = emailSendHistories.getLatestByFormApplication();

        return EmailSendStatusQuery.from(latestEmailSendHistories.getAll());
    }

    @Transactional
    @Override
    public Long resendApplicationResultEmail(EmailResendApplicationResultCommand command) {
        Club club = clubService.getByUserId(command.userId());
        Form form = formService.getById(command.formId());
        validateEqualsClub(club, form);

        FormEmailSendHistory latestFormEmailHistory = formEmailSendHistoryService.getLatestByFormIdAndApplicationStatus(
                command.formId(),
                command.target());

        String latestTitle = latestFormEmailHistory.getTitle();
        String latestFormEmailHistoryEmailContent = latestFormEmailHistory.getEmailContent();

        EmailContent emailContent = EmailContent.of(
                latestTitle, latestFormEmailHistoryEmailContent, club);

        List<EmailSendStatus> resendTargetStatuses = EmailSendStatus.resendTargets();

        EmailSendHistories latestEmailSendHistories =
                emailSendHistoryService.getLatestByFormIdAndStatuses(
                        command.formId(), resendTargetStatuses, command.target());

        List<FormApplication> formApplications = latestEmailSendHistories.getAll().stream()
                .map(EmailSendHistory::getFormApplication)
                .toList();

        if (formApplications.isEmpty()) {
            throw new NoEmailReSendTargetException();
        }

        FormEmailSendHistory newFormEmailSendHistory = formEmailSendHistoryService.create(
                form, latestTitle, command.target(), latestFormEmailHistoryEmailContent);

        List<FormResultSendingEmailInfo> reSendingEmailInfos = createPendingEmailInfos(
                formApplications, newFormEmailSendHistory, emailContent);

        applicationEventPublisher.publishEvent(new SendFormResultEvent(reSendingEmailInfos));

        return newFormEmailSendHistory.getId();
    }

    @Override
    public EmailSendStatusOverviewQuery getEmailSendStatusOverviewByFormId(User user, Long formId) {
        validateEqualsClub(clubService.getByUserId(user.getId()), formService.getById(formId));
        List<EmailSendHistory> latestHistoriesPerApplication =
                emailSendHistoryService.getLatestPerApplicationByFormIdAndStatuses(
                        formId, FormApplicationStatus.APPLICATION_RESULT_STATUSES);

        Map<FormApplicationStatus, EmailSendHistories> historiesByStatus =
                latestHistoriesPerApplication.stream()
                        .collect(Collectors.groupingBy(
                                history -> history.getFormEmailSendHistory().getFormApplicationStatus(),
                                Collectors.collectingAndThen(Collectors.toList(), EmailSendHistories::new)
                        ));

        List<EmailSendStatusOverviewInfoQuery> infos = FormApplicationStatus.APPLICATION_RESULT_STATUSES.stream()
                .map(status -> {
                    EmailSendHistories histories = historiesByStatus.getOrDefault(
                            status, new EmailSendHistories(List.of()));

                    if (histories.getAll().isEmpty()) {
                        return EmailSendStatusOverviewInfoQuery.empty(status);
                    }

                    return EmailSendStatusOverviewInfoQuery.of(
                            status,
                            histories.getLastSentAt(),
                            histories.getSuccessCount(),
                            histories.getFailCount());
                }).toList();

        return EmailSendStatusOverviewQuery.of(infos);
    }

    private List<FormResultSendingEmailInfo> createPendingEmailInfos(
            List<FormApplication> formApplications, FormEmailSendHistory
                    newFormEmailSendHistory,
            EmailContent emailContent) {
        return formApplications.stream()
                .map(application -> {
                    EmailSendHistory emailSendHistory = emailSendHistoryService.save(
                            EmailSendHistory.createPending(application, newFormEmailSendHistory)
                    );
                    return new FormResultSendingEmailInfo(
                            emailSendHistory.getId(),
                            application.getEmail(),
                            application.getName(),
                            emailContent
                    );
                })
                .toList();
    }

    private void validateEqualsClub(Club club, Form form) {
        if (form.isNotEqualClubId(club.getId())) {
            throw new NonHaveFormAuthority();
        }
    }

    private void validateDuplicationDate(
            Club club,
            LocalDate startDate,
            LocalDate endDate
    ) {
        List<Form> overlappingForms = formService.findOverlappingForms(club.getId(), startDate,
                endDate);

        if (!overlappingForms.isEmpty()) {
            throw new OverlapFormPeriodException();
        }
    }

    private void validateDuplicationDateExcludingSelf(
            Club club,
            LocalDate startDate,
            LocalDate endDate,
            Long formId
    ) {
        List<Form> overlappingForms = formService.findOverlappingForms(club.getId(), startDate,
                        endDate)
                .stream()
                .filter(form -> !form.isEqualsById(formId))
                .toList();

        if (!overlappingForms.isEmpty()) {
            throw new OverlapFormPeriodException();
        }
    }

    private void validateEndDate(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new InvalidFormEndDateException();
        }
    }

    private List<FormField> toUpdateFormFields(Form originform,
            List<UpdateFormFieldCommand> updateFormFieldCommands) {
        return updateFormFieldCommands.stream()
                .map(formFieldCommand -> formFieldCommand.toEntity(originform))
                .toList();
    }

    private List<FormField> toCreateFormFields(Form savedForm,
            List<CreateFormFieldCommand> createFormFieldCommands) {
        return createFormFieldCommands.stream()
                .map(formFieldCommand -> formFieldCommand.toEntity(savedForm))
                .toList();
    }

    private Collection<FormApplication> distinctByStudentNumber(List<FormApplication> formApplications) {
        return formApplications.stream()
                .collect(Collectors.toMap(
                        FormApplication::getStudentNumber,
                        Function.identity(),
                        (firstApplication, duplicatedApplication) -> firstApplication,
                        LinkedHashMap::new
                ))
                .values();
    }
}
