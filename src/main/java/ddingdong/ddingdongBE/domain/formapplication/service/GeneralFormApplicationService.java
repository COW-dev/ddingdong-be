package ddingdong.ddingdongBE.domain.formapplication.service;

import ddingdong.ddingdongBE.common.exception.PersistenceException.ResourceNotFound;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplication;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationSortType;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationStatus;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GeneralFormApplicationService implements FormApplicationService {

    private final FormApplicationRepository formApplicationRepository;

    @Transactional
    @Override
    public FormApplication create(FormApplication formApplication) {
        return formApplicationRepository.save(formApplication);
    }

    @Override
    public FormApplication getByIdAndFormId(Long applicationId, Long formId) {
        return formApplicationRepository.findById(applicationId)
                .filter(formApplication -> formApplication.isBelongTo(formId))
                .orElseThrow(() -> createNotFoundException(applicationId));
    }

    @Override
    public List<FormApplication> getAllByIdsAndFormId(List<Long> applicationIds, Long formId) {
        Map<Long, FormApplication> formApplicationsById = formApplicationRepository.findAllById(applicationIds)
                .stream()
                .filter(formApplication -> formApplication.isBelongTo(formId))
                .collect(Collectors.toMap(FormApplication::getId, Function.identity()));
        return applicationIds.stream()
                .distinct()
                .map(applicationId -> Optional.ofNullable(formApplicationsById.get(applicationId))
                        .orElseThrow(() -> createNotFoundException(applicationId)))
                .toList();
    }

    @Override
    public List<FormApplication> getAllFinalPassedByFormId(Long formId) {
        return formApplicationRepository.findAllFinalPassedByFormId(formId);
    }

    @Override
    public List<FormApplication> getAllByForm(Form form, FormApplicationSortType sortType) {
        return formApplicationRepository.findAllByForm(form, sortType.getSort());
    }

    @Override
    public List<FormApplication> getAllByFormIdAndFormApplicationStatus(Long formId, FormApplicationStatus status) {
        return formApplicationRepository.getAllByFormIdAndStatus(formId, status);
    }

    private ResourceNotFound createNotFoundException(Long applicationId) {
        return new ResourceNotFound("주어진 id로 해당 지원자를 찾을 수 없습니다.:" + applicationId);
    }
}
