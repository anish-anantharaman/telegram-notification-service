package com.anish.telegram.integration;

import com.anish.telegram.config.properties.TelegramProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "telegram.base-url=https://telegram.test",
        "telegram.bot-token=test-token"
})
class ApplicationContextTest {

    @Autowired
    private TelegramProperties properties;

    @Test
    void contextLoads() {
        assertThat(properties).isNotNull();
    }

    @Test
    void propertiesAreBoundFromConfiguration() {
        assertThat(properties.baseUrl()).isEqualTo("https://telegram.test");
        assertThat(properties.botToken()).isEqualTo("test-token");
    }
}
