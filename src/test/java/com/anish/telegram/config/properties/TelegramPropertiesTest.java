package com.anish.telegram.config.properties;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TelegramPropertiesTest {

    @Test
    void botBasePathCombinesBaseUrlAndToken() {
        TelegramProperties properties = new TelegramProperties("https://api.telegram.org", "abc:123");

        assertThat(properties.botBasePath()).isEqualTo("https://api.telegram.org/botabc:123");
    }

    @Test
    void trailingSlashOnBaseUrlProducesDoubleSlash() {
        // Pins current behaviour: the base URL is not normalised.
        TelegramProperties properties = new TelegramProperties("https://api.telegram.org/", "abc:123");

        assertThat(properties.botBasePath()).isEqualTo("https://api.telegram.org//botabc:123");
    }
}
