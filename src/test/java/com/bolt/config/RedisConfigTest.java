package com.bolt.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class RedisConfigTest {

    private final RedisConfig redisConfig = new RedisConfig();

    @Test
    void disablesPeerVerificationWhenVerifyPeerFalseAndRedissUrl() {
        AppConfig appConfig = new AppConfig();
        appConfig.setRedisSslVerifyPeer(false);
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.data.redis.url", "rediss://:secret@ec2-host.compute-1.amazonaws.com:6380");

        LettuceClientConfigurationBuilderCustomizer customizer = redisConfig.lettuceSslCustomizer(appConfig, env);
        LettuceClientConfiguration.LettuceClientConfigurationBuilder builder = LettuceClientConfiguration.builder();
        customizer.customize(builder);
        LettuceClientConfiguration clientConfig = builder.build();

        assertThat(clientConfig.isUseSsl()).isTrue();
        assertThat(clientConfig.isVerifyPeer()).isFalse();
    }

    @Test
    void preservesPeerVerificationWhenVerifyPeerTrue() {
        AppConfig appConfig = new AppConfig();
        appConfig.setRedisSslVerifyPeer(true);
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.data.redis.url", "rediss://:secret@upstash.io:6379");

        LettuceClientConfigurationBuilderCustomizer customizer = redisConfig.lettuceSslCustomizer(appConfig, env);
        LettuceClientConfiguration.LettuceClientConfigurationBuilder builder = LettuceClientConfiguration.builder();
        builder.useSsl();
        customizer.customize(builder);
        LettuceClientConfiguration clientConfig = builder.build();

        assertThat(clientConfig.isUseSsl()).isTrue();
        assertThat(clientConfig.isVerifyPeer()).isTrue();
    }

    @Test
    void doesNotEnableSslForPlainRedisUrlOrMissingUrl() {
        AppConfig appConfig = new AppConfig();
        appConfig.setRedisSslVerifyPeer(false);

        for (String url : new String[] { "redis://localhost:6379", "" }) {
            MockEnvironment env = new MockEnvironment();
            if (!url.isEmpty()) {
                env.setProperty("spring.data.redis.url", url);
            }
            LettuceClientConfigurationBuilderCustomizer customizer = redisConfig.lettuceSslCustomizer(appConfig, env);
            LettuceClientConfiguration.LettuceClientConfigurationBuilder builder = LettuceClientConfiguration.builder();
            customizer.customize(builder);
            LettuceClientConfiguration clientConfig = builder.build();

            assertThat(clientConfig.isUseSsl()).isFalse();
        }
    }
}
