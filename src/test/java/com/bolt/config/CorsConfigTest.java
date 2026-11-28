package com.bolt.config;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    private static class InspectableCorsRegistry extends CorsRegistry {
        Map<String, CorsConfiguration> configurations() {
            return super.getCorsConfigurations();
        }
    }

    @Test
    void registersConfiguredOriginsWithCredentialsAndExposedLocation() {
        AppConfig appConfig = new AppConfig();
        appConfig.setCorsAllowedOrigins(List.of("https://bolt.vercel.app/", "http://localhost:5173"));

        InspectableCorsRegistry registry = new InspectableCorsRegistry();
        new CorsConfig(appConfig).addCorsMappings(registry);

        CorsConfiguration cors = registry.configurations().get("/**");
        assertThat(cors).isNotNull();
        assertThat(cors.getAllowedOrigins()).containsExactly("https://bolt.vercel.app", "http://localhost:5173");
        assertThat(cors.getAllowCredentials()).isTrue();
        assertThat(cors.getExposedHeaders()).containsExactly("Location");
    }

    @Test
    void skipsRegistrationWhenOriginsListIsEmpty() {
        AppConfig appConfig = new AppConfig();
        appConfig.setCorsAllowedOrigins(List.of());

        InspectableCorsRegistry registry = new InspectableCorsRegistry();
        new CorsConfig(appConfig).addCorsMappings(registry);

        assertThat(registry.configurations()).isEmpty();
    }
}
