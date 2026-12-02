package ddingdong.ddingdongBE.domain.form.service;

import ddingdong.ddingdongBE.domain.form.entity.MemberRegisterMode;
import ddingdong.ddingdongBE.domain.form.service.dto.command.CreateFormCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.EmailResendApplicationResultCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.EmailSendApplicationResultCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.UpdateFormCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.command.UpdateFormEndDateCommand;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendCountQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusOverviewQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.EmailSendStatusQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormListQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.FormStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.MultipleFieldStatisticsQuery;
import ddingdong.ddingdongBE.domain.form.service.dto.query.SingleFieldStatisticsQuery;
import ddingdong.ddingdongBE.domain.user.entity.User;
import java.util.List;

public interface FacadeCentralFormService {

    void createForm(CreateFormCommand command);

    void updateForm(UpdateFormCommand command);

    void deleteForm(Long formId, User user);

    List<FormListQuery> getAllMyForm(User user);

    FormQuery getForm(Long formId);

    FormStatisticsQuery getStatisticsByForm(User user, Long formId);

    MultipleFieldStatisticsQuery getMultipleFieldStatistics(User user, Long fieldId);

    void registerApplicantAsMember(Long userId, Long formId, MemberRegisterMode mode);

    SingleFieldStatisticsQuery getTextFieldStatistics(User user, Long fieldId);

    Long sendApplicationResultEmail(EmailSendApplicationResultCommand command);

    void updateFormEndDate(UpdateFormEndDateCommand command);

    EmailSendCountQuery getEmailSendCountByFormEmailSendHistoryId(User user, Long formEmailSendHistoryId);

    EmailSendStatusQuery getEmailSendStatusByFormIdAndFormApplicationStatus(User user, Long formId, String formApplicationStatus);

    Long resendApplicationResultEmail(EmailResendApplicationResultCommand command);

    EmailSendStatusOverviewQuery getEmailSendStatusOverviewByFormId(User user, Long formId);
}
