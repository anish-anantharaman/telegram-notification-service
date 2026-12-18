package com.anish.telegram.handler;

import com.anish.telegram.dto.ApiResponseDto;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @SuppressWarnings("unused")
    private void target(String ignored) { }

    @Test
    void validationErrorsAreMappedTo400WithJoinedFieldMessages() throws Exception {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
        binding.addError(new FieldError("request", "title", "must not be blank"));
        binding.addError(new FieldError("request", "url", "must be a valid URL"));
        MethodParameter parameter = new MethodParameter(
                getClass().getDeclaredMethod("target", String.class), 0);

        ResponseEntity<Object> response = handler.handleValidationErrors(
                new MethodArgumentNotValidException(parameter, binding));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ApiResponseDto body = (ApiResponseDto) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.statusCode()).isEqualTo(400);
        assertThat(body.message()).isEqualTo("title : must not be blank; url : must be a valid URL; ");
        assertThat(body.data()).isEqualTo(false);
    }

    @Test
    void anyOtherExceptionIsMappedTo500WithGenericMessage() {
        ResponseEntity<Object> response = handler.handleServerError(new IllegalStateException("secret internals"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        ApiResponseDto body = (ApiResponseDto) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.message()).isEqualTo("Failed to queue the notification");
        assertThat(body.message()).doesNotContain("secret");
        assertThat(body.data()).isEqualTo(false);
    }
}
