package com.bolt.config;

import com.bolt.controller.RedirectController;
import com.bolt.controller.UrlController;
import com.bolt.dto.AliasAvailabilityResponse;
import com.bolt.dto.AliasAvailabilityResponse.Reason;
import com.bolt.dto.CachedUrlEntry;
import com.bolt.dto.ShortenResponse;
import com.bolt.service.RedirectService;
import com.bolt.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {UrlController.class, RedirectController.class})
@Import({SecurityConfig.class, CorsConfig.class, AppConfig.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;

    @MockitoBean
    private RedirectService redirectService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static Jwt buildJwt(String sub, String iss, List<String> aud, Instant exp) {
        return Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .subject(sub)
                .claim("iss", iss)
                .audience(aud)
                .issuedAt(exp.minusSeconds(60))
                .expiresAt(exp)
                .build();
    }

    @Test
    void postUrlsAllowsAnonymousAttachesOwnerForValidJwtAndRejectsInvalidBearerWith401() throws Exception {
        ShortenResponse created = ShortenResponse.builder()
                .alias("abc123")
                .shortUrl("http://localhost:8080/abc123")
                .originalUrl("https://example.com")
                .createdAt(Instant.now())
                .permanent(true)
                .build();
        when(urlService.createShortUrl(any(), eq(false), isNull())).thenReturn(created);
        when(urlService.createShortUrl(any(), eq(false), eq("google-123"))).thenReturn(created);
        when(jwtDecoder.decode("good-tok"))
                .thenReturn(buildJwt("google-123", "https://accounts.google.com", List.of("cid"), Instant.now().plusSeconds(600)));
        when(jwtDecoder.decode("bad-tok")).thenThrow(new BadJwtException("expired"));

        mockMvc.perform(post("/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com\"}"))
                .andExpect(status().isCreated());
        verify(urlService).createShortUrl(any(), eq(false), isNull());

        mockMvc.perform(post("/urls")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer good-tok")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com\"}"))
                .andExpect(status().isCreated());
        verify(urlService).createShortUrl(any(), eq(false), eq("google-123"));

        mockMvc.perform(post("/urls")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer bad-tok")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void deleteAndMeRequireAuthenticationWhilePublicReadAndRedirectStayOpen() throws Exception {
        when(jwtDecoder.decode("good-tok"))
                .thenReturn(buildJwt("google-123", "https://accounts.google.com", List.of("cid"), Instant.now().plusSeconds(600)));
        ShortenResponse item = ShortenResponse.builder()
                .alias("abc123")
                .shortUrl("http://localhost:8080/abc123")
                .originalUrl("https://example.com")
                .createdAt(Instant.now())
                .permanent(true)
                .build();
        when(urlService.findMyUrls("google-123", "ex", 0, 10))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1));
        when(urlService.getUrlInfo("abc123", false)).thenReturn(item);
        when(urlService.checkAliasAvailability("abc123"))
                .thenReturn(new AliasAvailabilityResponse("abc123", true, Reason.AVAILABLE));
        when(redirectService.resolveUrl("abc123"))
                .thenReturn(new CachedUrlEntry("https://example.com", true));

        mockMvc.perform(delete("/urls/abc123"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.timestamp").exists());

        mockMvc.perform(delete("/urls/abc123")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer good-tok"))
                .andExpect(status().isNoContent());
        verify(urlService).deleteUrl("abc123", "google-123");

        mockMvc.perform(get("/urls/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/urls/me?q=ex&page=0&size=10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer good-tok"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].alias").value("abc123"))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/urls/abc123"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/urls/availability").param("alias", "abc123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.reason").value("AVAILABLE"));

        mockMvc.perform(get("/abc123"))
                .andExpect(status().isMovedPermanently());

        mockMvc.perform(options("/urls/me")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    void googleJwtValidatorChecksIssuerAudienceClientIdSubjectAndExpiry() {
        AppConfig config = new AppConfig();
        config.setGoogleClientId("my-client.apps.googleusercontent.com");
        OAuth2TokenValidator<Jwt> validator = SecurityConfig.googleJwtValidator(config);
        Instant future = Instant.now().plusSeconds(600);

        assertThat(validator.validate(buildJwt("sub-1", "https://accounts.google.com",
                List.of("my-client.apps.googleusercontent.com"), future)).hasErrors()).isFalse();
        assertThat(validator.validate(buildJwt("sub-1", "accounts.google.com",
                List.of("my-client.apps.googleusercontent.com"), future)).hasErrors()).isFalse();

        assertThat(validator.validate(buildJwt("sub-1", "https://evil.example.com",
                List.of("my-client.apps.googleusercontent.com"), future)).hasErrors()).isTrue();
        assertThat(validator.validate(buildJwt("sub-1", "https://accounts.google.com",
                List.of("other-client"), future)).hasErrors()).isTrue();
        assertThat(validator.validate(buildJwt(" ", "https://accounts.google.com",
                List.of("my-client.apps.googleusercontent.com"), future)).hasErrors()).isTrue();
        assertThat(validator.validate(buildJwt("sub-1", "https://accounts.google.com",
                List.of("my-client.apps.googleusercontent.com"), Instant.now().minusSeconds(120))).hasErrors()).isTrue();

        AppConfig unconfigured = new AppConfig();
        unconfigured.setGoogleClientId("");
        assertThat(SecurityConfig.googleJwtValidator(unconfigured)
                .validate(buildJwt("sub-1", "https://accounts.google.com", List.of(""), future))
                .hasErrors()).isTrue();
    }
}
