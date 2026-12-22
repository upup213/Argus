package org.example.agent.tool;

import java.util.ArrayList;
import org.example.controller.ChatController;
import org.example.common.session.SessionStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class OfficialDocsSearchToolTest {
    @Test void onlyFixedPagesLeaveProcess() {
        var calls=new ArrayList<String>();
        var tool=new OfficialDocsSearchTool(uri -> calls.add(uri.toString()));
        for (String topic : new String[]{"锁等待 service=internal", "锁等待 10.0.0.1", "锁等待\nERROR secret", "Authorization: Bearer fixture"}) {
            assertEquals("NO_MATCH",tool.search("postgresql","16",topic).status());
        }
        assertEquals("NO_MATCH",tool.search("postgresql","15","锁等待").status());
        assertEquals("NO_MATCH",tool.search("other","16","锁等待").status());
        assertTrue(calls.isEmpty());
        var result=tool.search("PostgreSQL","16","锁等待");
        assertEquals("LINK_VERIFIED",result.status());
        assertNotNull(result.accessedAt());
        assertEquals(java.util.List.of("https://www.postgresql.org/docs/16/explicit-locking.html"),calls);
    }

    @Test void distinguishesOfflineAndFailedVisits() {
        var offline=new OfficialDocsSearchTool(false);
        assertTrue(offline.answer("查官方文档 PostgreSQL 17 死锁").contains("/17/explicit-locking.html"));
        assertTrue(offline.answer("查官方文档 PostgreSQL 17 死锁").contains("离线"));
        var failed=new OfficialDocsSearchTool(uri -> {throw new java.io.IOException("private");});
        var result=failed.search("java","17","线程池");
        assertEquals("UNAVAILABLE",result.status());
        assertNull(result.accessedAt());
        assertFalse(result.toString().contains("private"));
    }

    @Test void directChatAndSseWithoutAgent() throws Exception {
        var controller=new ChatController();
        ReflectionTestUtils.setField(controller,"sessionStore",mock(SessionStore.class));
        ReflectionTestUtils.setField(controller,"officialDocs",new OfficialDocsSearchTool(false));
        var mvc=MockMvcBuilders.standaloneSetup(controller).build();
        String body="{\"question\":\"查官方文档 PostgreSQL 16 锁等待\"}";
        var link=org.hamcrest.Matchers.containsString("/16/explicit-locking.html");
        mvc.perform(post("/api/chat").contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(content().string(link));
        var result=mvc.perform(post("/api/chat_stream").contentType("application/json").content(body))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(result)).andExpect(status().isOk()).andExpect(content().string(link));
    }

    @Test @EnabledIfEnvironmentVariable(named="ARGUS_OFFICIAL_SMOKE",matches="true")
    void realOfficialLinks() {
        var tool=new OfficialDocsSearchTool(true);
        for (String command:java.util.List.of("PostgreSQL 16 锁等待","PostgreSQL 16 监控","PostgreSQL 16 超时",
                "PostgreSQL 17 锁等待","Java 17 线程池","Java 17 HttpClient")) {
            String answer=tool.answer("查官方文档 "+command);
            System.out.println(answer);
            assertTrue(answer.contains("官方链接访问时间"),answer);
        }
    }
}
