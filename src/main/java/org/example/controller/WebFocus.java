package org.example.controller;

import org.example.asset.Assets;
import org.example.common.session.RedisSessionStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.UUID;

/** Stores an authenticated user's last confirmed target, with no permissions attached. */
@Component
public class WebFocus {
    record Target(String environment, String serviceId, String deploymentId) {
        static Target from(Assets.Match match) {
            return new Target(match.environment(), match.service().id(), match.deployment().id());
        }
    }
    record Snapshot(String version, Target target) {}
    private record Entry(String value, Instant deadline) {}
    private static final Duration TTL = Duration.ofMinutes(30);
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(WebFocus.class);
    private final boolean shared;
    private final java.util.function.Supplier<RedisSessionStore> redis;
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();
    private final Clock clock;
    private final int limit;

    @Autowired
    WebFocus(@Value("${session.store:redis}") String mode, ObjectProvider<RedisSessionStore> redis) {
        this("redis".equals(mode), redis::getObject, Clock.systemUTC(), 10_000);
    }

    WebFocus(Clock clock, int limit) { this(false, null, clock, limit); }
    WebFocus(boolean shared, java.util.function.Supplier<RedisSessionStore> redis, Clock clock, int limit) {
        this.shared = shared;
        this.redis = redis;
        this.clock = clock;
        this.limit = limit;
    }

    Snapshot read(String actor, String session) {
        if (actor == null || session == null) return null;
        try {
            String raw = get(key(actor, session));
            if (raw == null) return new Snapshot("", null);
            var parts = raw.split("\\|", -1);
            if (!parts[0].matches("[0-9a-f-]{36}")) return null;
            if (parts.length == 1) return new Snapshot(raw, null);
            if (parts.length != 4 || !id(parts[1]) || !id(parts[2]) || !id(parts[3])) return null;
            return new Snapshot(raw, new Target(parts[1], parts[2], parts[3]));
        } catch (RuntimeException e) {
            LOG.warn("会话目标读取失败 {}", e.getClass().getSimpleName());
            return null;
        }
    }

    boolean current(String actor, String session, Snapshot snapshot) {
        return snapshot != null && snapshot.equals(read(actor, session));
    }

    Snapshot begin(String actor, String session) {
        String version = UUID.randomUUID().toString();
        try {
            put(key(actor, session), version);
            return new Snapshot(version, null);
        } catch (RuntimeException e) {
            LOG.warn("会话目标写入失败 {}", e.getClass().getSimpleName());
            return null;
        }
    }

    Snapshot beginIfUnchanged(String actor, String session, Snapshot expected) {
        var next = new Snapshot(UUID.randomUUID().toString(), null);
        return swap(actor, session, expected, next.version()) ? next : null;
    }

    boolean confirm(String actor, String session, Snapshot ticket, Target target) {
        if (ticket == null || ticket.target() != null || ticket.version().isEmpty() || target == null
                || !id(target.environment()) || !id(target.serviceId()) || !id(target.deploymentId())) return false;
        return swap(actor, session, ticket, String.join("|", ticket.version(), target.environment(), target.serviceId(), target.deploymentId()));
    }

    void clear(String actor, String session) {
        // Invalidate holders of an empty or populated snapshot, including work on other instances.
        put(key(actor, session), UUID.randomUUID().toString());
    }

    private boolean swap(String actor, String session, Snapshot expected, String value) {
        if (expected == null) return false;
        try {
            String id = key(actor, session);
            if (shared) return redis.get().replaceFocus(id, expected.version(), value, TTL);
            return compareLocal(id, expected.version(), value);
        } catch (RuntimeException e) {
            LOG.warn("会话目标更新失败 {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private String get(String key) { return shared ? redis.get().readFocus(key) : readLocal(key); }
    private void put(String key, String value) {
        if (shared) redis.get().writeFocus(key, value, TTL);
        else writeLocal(key, value);
    }

    private synchronized String readLocal(String key) {
        var entry = entries.get(key);
        if (entry == null) return null;
        if (clock.instant().isBefore(entry.deadline())) return entry.value();
        entries.remove(key);
        return null;
    }

    private synchronized void writeLocal(String key, String value) {
        entries.remove(key);
        while (entries.size() >= limit) entries.remove(entries.keySet().iterator().next());
        entries.put(key, new Entry(value, clock.instant().plus(TTL)));
    }

    private synchronized boolean compareLocal(String key, String expected, String value) {
        if (!expected.equals(Objects.toString(readLocal(key), ""))) return false;
        writeLocal(key, value);
        return true;
    }

    private static boolean id(String value) { return value != null && value.matches("[A-Za-z0-9_.-]{1,64}"); }
    private static String key(String actor, String session) {
        if (actor == null || session == null) throw new IllegalArgumentException("Missing authenticated session scope");
        try {
            String input = actor.length() + ":" + actor + session;
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
