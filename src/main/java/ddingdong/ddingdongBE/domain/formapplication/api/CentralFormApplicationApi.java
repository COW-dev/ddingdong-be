package ddingdong.ddingdongBE.domain.formapplication.api;

import ddingdong.ddingdongBE.auth.PrincipalDetails;
import ddingdong.ddingdongBE.domain.formapplication.controller.dto.request.UpdateFormApplicationNoteRequest;
import ddingdong.ddingdongBE.domain.formapplication.controller.dto.response.FormApplicationResponse;
import ddingdong.ddingdongBE.domain.formapplication.controller.dto.request.UpdateFormApplicationStatusRequest;
import ddingdong.ddingdongBE.domain.formapplication.controller.dto.response.MyAllFormApplicationsResponse;
import ddingdong.ddingdongBE.domain.formapplication.entity.FormApplicationSortType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Form - Club", description = "Form API")
@RequestMapping("/server/central")
public interface CentralFormApplicationApi {
    @Operation(summary = "지원자 전체 조회 API",
            description = "sort=SUBMITTED(기본값): 먼저 지원한 순서대로 조회합니다.\n"
                    + "sort=NAME: 이름 가나다순으로 조회합니다. 이름이 같으면 먼저 지원한 순서를 따릅니다.")
    @ApiResponse(responseCode = "200", description = "지원자 전체 조회 성공",
            content = @Content(schema = @Schema(implementation = MyAllFormApplicationsResponse.class)))
    @ResponseStatus(HttpStatus.OK)
    @SecurityRequirement(name = "AccessToken")
    @GetMapping("/my/forms/{formId}/applications")
    MyAllFormApplicationsResponse getAllFormApplication(
            @PathVariable("formId") Long formId,
            @Parameter(description = "정렬 기준 (SUBMITTED: 지원 순서, NAME: 이름 가나다순)")
            @RequestParam(name = "sort", defaultValue = "SUBMITTED") FormApplicationSortType sort,
            @AuthenticationPrincipal PrincipalDetails principalDetails
    );

    @Operation(summary = "지원자 상세 조회 API")
    @ApiResponse(responseCode = "200", description = "지원자 상세 조회 성공",
            content = @Content(schema = @Schema(implementation = FormApplicationResponse.class)))
    @ResponseStatus(HttpStatus.OK)
    @SecurityRequirement(name = "AccessToken")
    @GetMapping("/my/forms/{formId}/applications/{applicationId}")
    FormApplicationResponse getFormApplication(
            @PathVariable("formId") Long formId,
            @PathVariable("applicationId") Long applicationId,
            @AuthenticationPrincipal PrincipalDetails principalDetails
    );

    @Operation(summary = "지원자 상태 수정 API")
    @ApiResponse(responseCode = "204", description = "지원자 상태 수정 성공")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "AccessToken")
    @PatchMapping("/my/forms/{formId}/applications")
    void updateFormApplicationStatus(
            @PathVariable("formId") Long formId,
            @AuthenticationPrincipal PrincipalDetails principalDetails,
            @Valid @RequestBody UpdateFormApplicationStatusRequest request
    );

    @Operation(summary = "지원자 메모하기 API")
    @ApiResponse(responseCode = "204", description = "지원자 메모하기 성공")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "AccessToken")
    @PatchMapping("/my/forms/{formId}/applications/{applicationId}")
    void updateFormApplicationNote(
            @PathVariable("formId") Long formId,
            @PathVariable("applicationId") Long applicationId,
            @AuthenticationPrincipal PrincipalDetails principalDetails,
            @Valid @RequestBody UpdateFormApplicationNoteRequest request
    );
}
