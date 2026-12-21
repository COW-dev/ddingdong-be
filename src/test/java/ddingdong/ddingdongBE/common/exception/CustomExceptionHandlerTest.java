package ddingdong.ddingdongBE.common.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class CustomExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new OversizedUploadController())
            .setControllerAdvice(new CustomExceptionHandler())
            .build();

    @DisplayName("업로드 가능한 크기를 넘는 파일을 보내면 413을 응답한다.")
    @Test
    void oversizedUpload() throws Exception {
        mockMvc.perform(post("/upload"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.message").value("업로드 가능한 파일 크기를 초과했습니다."));
    }

    @RestController
    private static class OversizedUploadController {

        @PostMapping("/upload")
        void upload() {
            throw new MaxUploadSizeExceededException(10L);
        }
    }
}
