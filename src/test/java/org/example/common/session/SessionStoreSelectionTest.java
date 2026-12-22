package org.example.common.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SessionStoreSelectionTest {
    final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(c -> c.getBeanFactory().setConversionService(
                    org.springframework.boot.convert.ApplicationConversionService.getSharedInstance()))
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
            .withPropertyValues("session.ttl=24h")
            .withUserConfiguration(InMemorySessionStore.class, RedisSessionStore.class);
    @Test void defaultsToRedis() {
        runner.run(c -> assertThat(c).hasSingleBean(SessionStore.class).hasSingleBean(RedisSessionStore.class));
    }
    @Test void explicitRedis() {
        runner.withPropertyValues("session.store=redis").run(c ->
                assertThat(c).hasSingleBean(SessionStore.class).hasSingleBean(RedisSessionStore.class));
    }
    @Test void memoryHasNoRedisDependency() {
        new ApplicationContextRunner().withUserConfiguration(InMemorySessionStore.class, RedisSessionStore.class)
                .withPropertyValues("session.store=memory").run(c ->
                        assertThat(c).hasSingleBean(SessionStore.class).hasSingleBean(InMemorySessionStore.class));
    }
}
