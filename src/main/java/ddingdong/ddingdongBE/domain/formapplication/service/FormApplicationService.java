package ddingdong.ddingdongBE.domain.formapplication.service;

import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationSortType;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import org.springframework.data.domain.Slice;

import java.util.List;

public interface FormApplicationService {

    FormApplication create(FormApplication formApplication);

    FormApplication getByIdAndFormId(Long applicationId, Long formId);

    List<FormApplication> getAllByIdsAndFormId(List<Long> applicationIds, Long formId);

    List<FormApplication> getAllFinalPassedByFormId(Long formId);

    List<FormApplication> getAllByForm(Form form, FormApplicationSortType sortType);

    List<FormApplication> getAllByFormIdAndFormApplicationStatus(Long formId, FormApplicationStatus status);
}
