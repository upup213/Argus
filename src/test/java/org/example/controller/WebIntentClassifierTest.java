package org.example.controller;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WebIntentClassifierTest {
    final WebIntentClassifier classifier = new WebIntentClassifier();
    final String live = """
            {"kind":"INVESTIGATE","target":"PREVIOUS","minutes":10,"timeText":"十分钟"}
            """;

    @Test void acceptsGroundedWindowAndReference() {
        var choice = classifier.parse(live, "刚才那个缓存，过去十分钟有没有掉线？");
        assertEquals(WebIntentClassifier.Kind.INVESTIGATE, choice.kind());
        assertEquals(WebIntentClassifier.Target.PREVIOUS, choice.target());
        assertEquals(10, choice.minutes());
    }

    @Test void rejectsUngroundedAndMalformedModelDecisions() {
        for (String output : new String[]{live + " {}", live.replace("10,", "\"10\","),
                live.replace("10,", "20,"), live.replace("\"kind\":", "\"unknown\":0,\"kind\":"),
                live.replace("PREVIOUS", "NAMED"), live.replace("\"minutes\":", "\"minutes\":5,\"minutes\":"),
                live.replace("十分钟", "10分钟"), live.replace("\"minutes\":", "\"environment\":\"prod\",\"minutes\":")}) {
            assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(output, "它过去十分钟有没有掉线？").kind(), output);
        }
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(live.replace("十分钟", "10分钟"), "它过去110分钟有没有掉线？").kind());
        assertEquals(WebIntentClassifier.Kind.DECLINE, classifier.parse(live, "不要查它十分钟内的可达性").kind());
    }

    @Test void reviewRequiresAnExactEventReferenceAndChangeCarriesNoActionArguments() {
        String id = "12345678-1234-1234-1234-123456789abc";
        String review = "{\"kind\":\"REVIEW\",\"target\":\"NONE\",\"eventId\":\"" + id + "\"}";
        assertEquals(id, classifier.parse(review, "复盘 " + id).eventId());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(review, "复盘 " + id + "extra").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(review, "复盘最近事件").kind());
        assertEquals(WebIntentClassifier.Kind.CHANGE, classifier.parse(
                "{\"kind\":\"CHANGE\",\"target\":\"NONE\"}", "现在重启缓存").kind());
        var noisyChange = classifier.parse("{\"kind\":\"CHANGE\",\"target\":\"NAMED\",\"service\":\"Redis\",\"environment\":\"lab\"}",
                "现在重启 lab 的 Redis");
        assertEquals(WebIntentClassifier.Kind.CHANGE, noisyChange.kind());
        assertNull(noisyChange.service());
        assertNull(noisyChange.environment());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(review.replace("REVIEW", "CHANGE"), "重启 " + id).kind());
    }

    @Test void scopesFocusByBothActorAndSessionAndExpiresIt() {
        var clock = new Clock() {
            Instant now = Instant.EPOCH;
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return now; }
        };
        var focus = new WebFocus(clock, 2);
        var target = new WebFocus.Target("lab", "cache", "redis-1");
        var ticket = focus.begin("alice", "session");
        assertTrue(focus.confirm("alice", "session", ticket, target));
        var confirmed = focus.read("alice", "session");
        assertEquals(target, confirmed.target());
        assertNull(focus.read("bob", "session").target());
        assertNull(focus.read("alice", "other").target());
        focus.clear("alice", "session");
        assertNull(focus.read("alice", "session").target());
        assertFalse(focus.current("alice", "session", confirmed));
        assertNull(focus.beginIfUnchanged("alice", "session", confirmed));
        assertFalse(focus.confirm("alice", "session", ticket, target));
        assertTrue(focus.confirm("alice", "session", focus.begin("alice", "session"), target));
        clock.now = Instant.EPOCH.plusSeconds(1800);
        assertNull(focus.read("alice", "session").target());
        assertTrue(focus.confirm("alice", "session", focus.begin("alice", "session"), target));
        focus.begin("alice", "next");
        focus.begin("alice", "third");
        assertNull(focus.read("alice", "session").target());
    }

    @Test void redisModeNeverReusesLocalTargetDuringFailure() {
        var focus = new WebFocus(true, () -> {throw new IllegalStateException("fixture");}, Clock.systemUTC(), 2);
        assertNull(focus.read("alice", "session"));
        assertNull(focus.begin("alice", "session"));
        assertThrows(IllegalStateException.class, () -> focus.clear("alice", "session"));
    }

    @Test void disableRequiresOneGroundedTargetAndNoOtherAction() {
        String previous = """
                {"kind":"DEACTIVATE","target":"PREVIOUS"}
                """;
        String named = """
                {"kind":"DEACTIVATE","target":"NAMED","deployment":"app-01"}
                """;
        assertEquals(WebIntentClassifier.Kind.DEACTIVATE, classifier.parse(previous,"把旧实例停用").kind());
        assertEquals(WebIntentClassifier.Kind.DEACTIVATE, classifier.parse(named,"停用 app-01 的登记").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(named,"停用 app-010").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(previous,"先不要停用").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(named.replace("NAMED","PREVIOUS"),"停用 app-01").kind());
        assertEquals(WebIntentClassifier.Kind.CLARIFY, classifier.parse(previous.replace("}",",\"action\":\"CONFIRM\"}"),"确认").kind());
    }
}
