package com.anish.telegram.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class AsyncConfigTest {

    private ThreadPoolTaskExecutor executor;

    @BeforeEach
    void setUp() {
        executor = (ThreadPoolTaskExecutor) new AsyncConfig().asyncExecutor();
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
        MDC.clear();
    }

    private String runAndReadMdc(String key) throws Exception {
        CompletableFuture<String> result = new CompletableFuture<>();
        executor.execute(() -> result.complete(MDC.get(key)));
        return result.get(2, TimeUnit.SECONDS);
    }

    @Test
    void executorHasExpectedPoolSettings() {
        assertThat(executor.getCorePoolSize()).isEqualTo(5);
        assertThat(executor.getMaxPoolSize()).isEqualTo(10);
        assertThat(executor.getThreadNamePrefix()).isEqualTo("Async-");
        assertThat(executor.getThreadPoolExecutor().getQueue().remainingCapacity()).isEqualTo(100);
    }

    @Test
    void mdcIsCopiedToTheWorkerThread() throws Exception {
        MDC.put("requestId", "req-1");

        assertThat(runAndReadMdc("requestId")).isEqualTo("req-1");
    }

    @Test
    void mdcDoesNotLeakIntoLaterTasksOnReusedThreads() throws Exception {
        MDC.put("requestId", "req-1");
        runAndReadMdc("requestId");
        MDC.clear();

        // More sequential tasks than core threads, so worker threads get reused.
        for (int i = 0; i < 12; i++) {
            assertThat(runAndReadMdc("requestId")).isNull();
        }
    }

    @Test
    void emptyCallerMdcDoesNotFailTheTask() throws Exception {
        MDC.clear();

        assertThat(runAndReadMdc("requestId")).isNull();
    }
}
