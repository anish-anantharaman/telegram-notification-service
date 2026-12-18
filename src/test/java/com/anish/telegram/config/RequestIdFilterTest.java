package com.anish.telegram.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

class RequestIdFilterTest {

    private static final String HEADER = "X-Request-Id";

    private final RequestIdFilter filter = new RequestIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final FilterChain chain = mock(FilterChain.class);

    @AfterEach
    void cleanUp() {
        MDC.clear();
    }

    @Test
    void incomingRequestIdIsEchoedAndAvailableInMdcDuringTheChain() throws Exception {
        request.addHeader(HEADER, "abc-123");
        AtomicReference<String> seenInChain = new AtomicReference<>();
        doAnswer(inv -> {
            seenInChain.set(MDC.get("requestId"));
            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilter(request, response, chain);

        assertThat(response.getHeader(HEADER)).isEqualTo("abc-123");
        assertThat(seenInChain.get()).isEqualTo("abc-123");
    }

    @Test
    void missingHeaderGetsGeneratedUuid() throws Exception {
        filter.doFilter(request, response, chain);

        assertThat(UUID.fromString(response.getHeader(HEADER))).isNotNull();
    }

    @Test
    void blankHeaderGetsGeneratedUuid() throws Exception {
        request.addHeader(HEADER, "   ");

        filter.doFilter(request, response, chain);

        assertThat(UUID.fromString(response.getHeader(HEADER))).isNotNull();
    }

    @Test
    void mdcIsClearedAfterTheChain() throws Exception {
        filter.doFilter(request, response, chain);

        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void mdcIsClearedWhenTheChainThrows() throws Exception {
        doThrow(new ServletException("boom")).when(chain).doFilter(any(), any());

        assertThatThrownBy(() -> filter.doFilter(request, response, chain))
                .isInstanceOf(ServletException.class);

        assertThat(MDC.get("requestId")).isNull();
    }
}
