package org.example.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatToolScopeTest {
    @Test void ordinaryChatAllowsOnlyItsArgumentFreeClock() {
        assertTrue(ChatService.allowedGeneralChatTool("getCurrentDateTime", "{}"));
        assertFalse(ChatService.allowedGeneralChatTool("queryMetricRange", "{}"));
        assertFalse(ChatService.allowedGeneralChatTool("getCurrentDateTime", "{\"instance\":\"other\"}"));
        assertFalse(ChatService.allowedGeneralChatTool("getCurrentDateTime", "{} {}"));
        assertFalse(ChatService.allowedGeneralChatTool("getCurrentDateTime", "[]"));
    }
}
