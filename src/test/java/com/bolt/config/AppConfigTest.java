package com.bolt.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppConfigTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void setBaseUrlStripsTrailingSlashesAndWhitespace() {
        AppConfig config = new AppConfig();

        config.setBaseUrl("  https://bolt.example.com///  ");
        assertThat(config.getBaseUrl()).isEqualTo("https://bolt.example.com");
        assertThat(validator.validate(config)).isEmpty();

        config.setBaseUrl("http://localhost:8080/");
        assertThat(config.getBaseUrl()).isEqualTo("http://localhost:8080");

        config.setBaseUrl(null);
        assertThat(config.getBaseUrl()).isNull();
    }

    @Test
    void validationRejectsBlankBaseUrlOrNonPositiveBounds() {
        AppConfig invalidBase = new AppConfig();
        invalidBase.setBaseUrl("   ");
        assertThat(validator.validate(invalidBase)).isNotEmpty();

        AppConfig invalidAliasLen = new AppConfig();
        invalidAliasLen.setAliasLength(0);
        assertThat(validator.validate(invalidAliasLen)).isNotEmpty();
    }

    @Test
    void setCorsAllowedOriginsNormalizesAndFiltersBlankEntries() {
        AppConfig config = new AppConfig();

        config.setCorsAllowedOrigins(Arrays.asList(
                " https://bolt.vercel.app/// ",
                "   ",
                null,
                "https://custom.example.com/"
        ));
        assertThat(config.getCorsAllowedOrigins())
                .containsExactly("https://bolt.vercel.app", "https://custom.example.com");

        config.setCorsAllowedOrigins(null);
        assertThat(config.getCorsAllowedOrigins()).isEmpty();
    }

    @Test
    void setCorsAllowedOriginsRejectsWildcard() {
        AppConfig config = new AppConfig();

        assertThatThrownBy(() -> config.setCorsAllowedOrigins(List.of("*")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Wildcard '*'");
    }
}
