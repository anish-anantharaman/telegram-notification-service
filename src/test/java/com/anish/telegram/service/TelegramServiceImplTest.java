package com.anish.telegram.service;

import com.anish.telegram.config.properties.TelegramProperties;
import com.anish.telegram.dto.NotificationRequestDto;
import com.anish.telegram.service.impl.TelegramServiceImpl;
import com.anish.telegram.support.WebClientStubs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TelegramServiceImplTest {

    @Mock
    private WebClient webClient;

    private TelegramServiceImpl service;

    @BeforeEach
    void setUp() {
        TelegramProperties properties = new TelegramProperties("https://telegram.test", "TOKEN");
        service = new TelegramServiceImpl(JsonMapper.builder().build(), webClient, properties);
    }

    private static NotificationRequestDto request(String title, String subtitle, String content) {
        return new NotificationRequestDto("42", title, subtitle, content, "Open", "https://example.com/x");
    }

    private JsonNode send(NotificationRequestDto request) {
        WebClientStubs.Chain chain = WebClientStubs.stub(webClient, Mono.just("{\"ok\":true}"));
        service.sendTelegramNotification(request);
        ArgumentCaptor<Object> body = ArgumentCaptor.forClass(Object.class);
        verify(chain.bodySpec()).bodyValue(body.capture());
        return (JsonNode) body.getValue();
    }

    @Test
    void payloadContainsChatIdParseModeAndFormattedText() {
        JsonNode payload = send(request("Server Down", "Prod Alert", "Down since 2 PM"));

        assertThat(payload.get("chat_id").asString()).isEqualTo("42");
        assertThat(payload.get("parse_mode").asString()).isEqualTo("HTML");
        assertThat(payload.get("text").asString())
                .isEqualTo("<b>Server Down</b>\n\n<i>Prod Alert</i>\n\nDown since 2 PM");
    }

    @Test
    void payloadContainsInlineKeyboardButton() {
        JsonNode payload = send(request("t", "s", "c"));

        JsonNode button = payload.get("reply_markup").get("inline_keyboard").get(0).get(0);
        assertThat(button.get("text").asString()).isEqualTo("Open");
        assertThat(button.get("url").asString()).isEqualTo("https://example.com/x");
    }

    @Test
    void postsToSendMessageEndpointOfTheBot() {
        WebClientStubs.Chain chain = WebClientStubs.stub(webClient, Mono.just("ok"));

        service.sendTelegramNotification(request("t", "s", "c"));

        ArgumentCaptor<URI> uri = ArgumentCaptor.forClass(URI.class);
        verify(chain.uriSpec()).uri(uri.capture());
        assertThat(uri.getValue().toString()).isEqualTo("https://telegram.test/botTOKEN/sendMessage");
    }

    @Test
    void errorsFromTelegramArePropagated() {
        WebClientStubs.stub(webClient, Mono.error(
                WebClientResponseException.create(500, "Server Error", HttpHeaders.EMPTY, new byte[0], null)));

        assertThatThrownBy(() -> service.sendTelegramNotification(request("t", "s", "c")))
                .isInstanceOf(WebClientResponseException.class);
    }

    @Test
    void connectionFailuresArePropagated() {
        WebClientStubs.stub(webClient, Mono.error(new IllegalStateException("connection refused")));

        assertThatThrownBy(() -> service.sendTelegramNotification(request("t", "s", "c")))
                .hasMessageContaining("connection refused");
    }

    @Test
    void htmlSpecialCharactersAreEscapedInTitleSubtitleAndContent() {
        JsonNode payload = send(request("a < b", "x & y", "<script>"));

        assertThat(payload.get("text").asString())
                .isEqualTo("<b>a &lt; b</b>\n\n<i>x &amp; y</i>\n\n&lt;script&gt;");
    }

    @Test
    void buttonUrlAndTitleAreNotEscaped() {
        JsonNode payload = send(new NotificationRequestDto("42", "t", "s", "c", "A & B", "https://example.com/?a=1&b=2"));

        JsonNode button = payload.get("reply_markup").get("inline_keyboard").get(0).get(0);
        assertThat(button.get("text").asString()).isEqualTo("A & B");
        assertThat(button.get("url").asString()).isEqualTo("https://example.com/?a=1&b=2");
    }
}
