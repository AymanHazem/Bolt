package com.bolt.config;

import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig
{
    private static final String REDISS_SCHEME = "rediss://";

    /**
     * Allow connecting to managed Redis services using self-signed TLS certificates (e.g. Heroku Key-Value Store)
     * when {@code app.redis-ssl-verify-peer=false} and {@code spring.data.redis.url} uses {@code rediss://}.
     */
    @Bean
    public LettuceClientConfigurationBuilderCustomizer lettuceSslCustomizer(
        AppConfig appConfig,
        Environment environment)
    {
        return builder ->
        {
            String redisUrl = environment.getProperty("spring.data.redis.url", "");
            if (!appConfig.isRedisSslVerifyPeer()
                && redisUrl.regionMatches(true, 0, REDISS_SCHEME, 0, REDISS_SCHEME.length()))
            {
                builder.useSsl().disablePeerVerification();
            }
        };
    }

    @Bean
    public RedisTemplate<String, String> redisTemplate(RedisConnectionFactory factory)
    {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public RedisTemplate<String, byte[]> redisByteTemplate(RedisConnectionFactory factory)
    {
        RedisTemplate<String, byte[]> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(RedisSerializer.byteArray());
        template.afterPropertiesSet();
        return template;
    }
}
