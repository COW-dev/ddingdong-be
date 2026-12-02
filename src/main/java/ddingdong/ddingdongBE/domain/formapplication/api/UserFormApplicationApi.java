package ddingdong.ddingdongBE.domain.formapplication.api;

import ddingdong.ddingdongBE.domain.formapplication.controller.dto.request.CreateFormApplicationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Form - User", description = "User Form API")
@RequestMapping("/server")
public interface UserFormApplicationApi {

    @Operation(summary = "지원하기 API")
    @ApiResponse(responseCode = "201", description = "지원하기 성공")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/forms/{formId}/applications")
    void createFormApplication(
            @PathVariable Long formId,
            @Valid @RequestBody CreateFormApplicationRequest request,
            @Parameter(name = "X-Device-Id", in = ParameterIn.HEADER,
                    description = "분석용 기기 ID (선택). 32자리 16진수 또는 하이픈 포함 36자리 UUID",
                    schema = @Schema(type = "string"))
            @RequestHeader(name = "X-Device-Id", required = false) List<String> deviceIdHeaders
    );
}
