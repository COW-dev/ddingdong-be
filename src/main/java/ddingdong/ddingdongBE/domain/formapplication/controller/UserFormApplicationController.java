package ddingdong.ddingdongBE.domain.formapplication.controller;

import ddingdong.ddingdongBE.analytics.service.dto.DeviceIdentity;
import ddingdong.ddingdongBE.domain.formapplication.api.UserFormApplicationApi;
import ddingdong.ddingdongBE.domain.formapplication.controller.dto.request.CreateFormApplicationRequest;
import ddingdong.ddingdongBE.domain.formapplication.service.FacadeUserFormApplicationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class UserFormApplicationController implements UserFormApplicationApi {

    private final FacadeUserFormApplicationService facadeUserFormApplicationService;

    @Override
    public void createFormApplication(Long formId,
            CreateFormApplicationRequest createFormApplicationRequest, List<String> deviceIdHeaders) {
        facadeUserFormApplicationService.createFormApplication(
                createFormApplicationRequest.toCommand(formId, DeviceIdentity.from(deviceIdHeaders)));
    }
}
