package com.anish.telegram.integration;

import com.anish.telegram.support.WebClientStubs;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "telegram.base-url=https://telegram.test",
        "telegram.bot-token=test-token"
})
class NotificationFlowTest {

    private static final String URL = "/api/v1/notifications";

    private static final String VALID_BODY = """
            {"chatId":"42","title":"T","subtitle":"S","content":"C","buttonTitle":"Open","url":"https://example.com"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WebClient webClient;

    @Test
    void happyPathReturns202AndSendsToTelegram() throws Exception {
        WebClientStubs.Chain chain = WebClientStubs.stub(webClient, Mono.just("{\"ok\":true}"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted());

        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> {
            org.mockito.ArgumentCaptor<URI> uri = org.mockito.ArgumentCaptor.forClass(URI.class);
            verify(chain.uriSpec()).uri(uri.capture());
            assertThat(uri.getValue().toString()).isEqualTo("https://telegram.test/bottest-token/sendMessage");
            verify(chain.bodySpec()).bodyValue(any());
        });
    }

    @Test
    void validationFailureReturns400AndNeverCallsTelegram() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        await().during(Duration.ofMillis(300)).atMost(Duration.ofSeconds(2))
                .untilAsserted(() -> verifyNoInteractions(webClient));
    }

    @Test
    void responseCarriesGeneratedRequestId() throws Exception {
        WebClientStubs.stub(webClient, Mono.just("ok"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted())
                .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void responseEchoesIncomingRequestId() throws Exception {
        WebClientStubs.stub(webClient, Mono.just("ok"));

        mockMvc.perform(post(URL).header("X-Request-Id", "my-id")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted())
                .andExpect(header().string("X-Request-Id", "my-id"));
    }

    @Test
    void telegramFailureStillReturns202AndIsNotRetried() throws Exception {
        WebClientStubs.stub(webClient, Mono.error(new IllegalStateException("telegram down")));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted());

        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> verify(webClient, times(1)).post());
        // No retry: the call count stays at one.
        await().during(Duration.ofMillis(300)).atMost(Duration.ofSeconds(2))
                .untilAsserted(() -> verify(webClient, times(1)).post());
    }

    @Test
    void sendRunsOnAsyncThreadWithRequestIdInMdc() throws Exception {
        AtomicReference<String> threadName = new AtomicReference<>();
        AtomicReference<String> requestId = new AtomicReference<>();
        doAnswer(inv -> {
            threadName.set(Thread.currentThread().getName());
            requestId.set(MDC.get("requestId"));
            throw new IllegalStateException("stop here");
        }).when(webClient).post();

        mockMvc.perform(post(URL).header("X-Request-Id", "trace-7")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted());

        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> {
            assertThat(threadName.get()).startsWith("Async-");
            assertThat(requestId.get()).isEqualTo("trace-7");
        });
    }
}
