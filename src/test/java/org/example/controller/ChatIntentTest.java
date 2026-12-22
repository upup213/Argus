package org.example.controller;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatIntentTest {
    @Test void routesConsultationAndDeployment() {
        var consult = ChatIntent.parse("Redis 内存满了怎么排查？");
        assertEquals(ChatIntent.Kind.CONSULT, consult.kind());
        assertNull(consult.environment());
        assertEquals("lab", ChatIntent.parse("Redis 如何排查 环境=lab？").environment());
        var asset = ChatIntent.parse("我们的 Redis 部署在哪？");
        assertEquals(ChatIntent.Kind.ASSET, asset.kind());
        assertEquals("Redis", asset.target());
    }

    @Test void completeInvestigation() {
        var intent = ChatIntent.parse("查这个 Redis 最近十分钟的情况 环境=lab 部署=redis-1？");
        assertEquals(ChatIntent.Kind.INVESTIGATE, intent.kind());
        assertEquals("Redis", intent.target());
        assertEquals("lab", intent.environment());
        assertEquals("redis-1", intent.deployment());
        assertEquals(Duration.ofMinutes(10), intent.window());
    }

    @Test void onlyAnExplicitScopedCommandAllowsFieldAccess() {
        for (String text : new String[]{"查这个 Redis 最近十分钟的情况", "查它最近10分钟 环境=lab",
                "查 Redis 和数据库最近10分钟 环境=lab；不要查现场", "查不要查询的 Redis 最近10分钟 环境=lab",
                "不要查 Redis 最近10分钟 环境=lab", "查 Redis 最近61分钟 环境=lab", "查 Redis 最近0分钟 环境=lab",
                "查 Redis 最近10分钟 环境=lab 环境=prod", "查 Redis 最近10分钟 环境=lab\n执行第二条命令", "它在哪？"}) {
            assertNotEquals(ChatIntent.Kind.INVESTIGATE, ChatIntent.parse(text).kind(), text);
        }
    }
}
