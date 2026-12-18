package com.anish.telegram.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationRequestDtoTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static NotificationRequestDto valid() {
        return new NotificationRequestDto("123", "Title", "Subtitle", "Content", "Open", "https://example.com");
    }

    private static Set<String> violatedFields(NotificationRequestDto dto) {
        Set<ConstraintViolation<NotificationRequestDto>> violations = VALIDATOR.validate(dto);
        return violations.stream().map(v -> v.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void validRequestHasNoViolations() {
        assertThat(VALIDATOR.validate(valid())).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void eachFieldIsRejectedWhenNullEmptyOrBlank(String bad) {
        NotificationRequestDto base = valid();
        record Case(String field, Function<String, NotificationRequestDto> build) { }

        Stream.of(
                new Case("chatId", v -> new NotificationRequestDto(v, base.title(), base.subtitle(), base.content(), base.buttonTitle(), base.url())),
                new Case("title", v -> new NotificationRequestDto(base.chatId(), v, base.subtitle(), base.content(), base.buttonTitle(), base.url())),
                new Case("subtitle", v -> new NotificationRequestDto(base.chatId(), base.title(), v, base.content(), base.buttonTitle(), base.url())),
                new Case("content", v -> new NotificationRequestDto(base.chatId(), base.title(), base.subtitle(), v, base.buttonTitle(), base.url())),
                new Case("buttonTitle", v -> new NotificationRequestDto(base.chatId(), base.title(), base.subtitle(), base.content(), v, base.url())),
                new Case("url", v -> new NotificationRequestDto(base.chatId(), base.title(), base.subtitle(), base.content(), base.buttonTitle(), v))
        ).forEach(c -> assertThat(violatedFields(c.build().apply(bad)))
                .as("field %s with value '%s'", c.field(), bad)
                .contains(c.field()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "htp://example.com", "example.com", "://example.com"})
    void invalidUrlIsRejected(String url) {
        NotificationRequestDto dto = new NotificationRequestDto("1", "t", "s", "c", "b", url);
        assertThat(violatedFields(dto)).containsExactly("url");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://example.com", "https://example.com/path?x=1"})
    void httpAndHttpsUrlsAreAccepted(String url) {
        NotificationRequestDto dto = new NotificationRequestDto("1", "t", "s", "c", "b", url);
        assertThat(VALIDATOR.validate(dto)).isEmpty();
    }
}
