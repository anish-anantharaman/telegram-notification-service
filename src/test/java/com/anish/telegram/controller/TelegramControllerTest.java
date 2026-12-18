package com.anish.telegram.controller;

import com.anish.telegram.dto.NotificationRequestDto;
import com.anish.telegram.service.TelegramService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TelegramController.class)
@TestPropertySource(properties = {
        "telegram.base-url=https://telegram.test",
        "telegram.bot-token=test-token"
})
class TelegramControllerTest {

    private static final String URL = "/api/v1/notifications";

    private static final String VALID_BODY = """
            {"chatId":"42","title":"T","subtitle":"S","content":"C","buttonTitle":"Open","url":"https://example.com"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TelegramService telegramService;

    @Test
    void validRequestReturns202AndCallsService() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.statusCode").value(202))
                .andExpect(jsonPath("$.statusMessage").value("Accepted"))
                .andExpect(jsonPath("$.message").value("Notification queued successfully"))
                .andExpect(jsonPath("$.data").value(true));

        ArgumentCaptor<NotificationRequestDto> captor = ArgumentCaptor.forClass(NotificationRequestDto.class);
        verify(telegramService).sendTelegramNotification(captor.capture());
        assertThat(captor.getValue().chatId()).isEqualTo("42");
        assertThat(captor.getValue().url()).isEqualTo("https://example.com");
    }

    @Test
    void invalidBodyReturns400ListingEveryFailingField() throws Exception {
        String body = """
                {"chatId":"","title":" ","subtitle":"S","content":"C","buttonTitle":"Open","url":"not-a-url"}
                """;

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400))
                .andExpect(jsonPath("$.data").value(false))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("chatId"),
                        org.hamcrest.Matchers.containsString("title"),
                        org.hamcrest.Matchers.containsString("url"))));

        verifyNoInteractions(telegramService);
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400))
                .andExpect(jsonPath("$.message").value("Malformed or unreadable JSON request body"))
                .andExpect(jsonPath("$.data").value(false));

        verifyNoInteractions(telegramService);
    }

    @Test
    void serviceFailureReturns500() throws Exception {
        doThrow(new RuntimeException("boom")).when(telegramService).sendTelegramNotification(any());

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.statusCode").value(500))
                .andExpect(jsonPath("$.message").value("Failed to queue the notification"))
                .andExpect(jsonPath("$.data").value(false));
    }
}
