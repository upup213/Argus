package org.example.asset;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.ai.support.ToolCallbacks;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ManualSearchToolTest {
    @Test void springCallbackChecksScopeAndReturnsVersionedHits() throws Exception {
        var catalog=mock(ManualCatalog.class);
        var tool=new ManualSearchTool(catalog,Set.of("uat"));
        var callback=ToolCallbacks.from(tool)[0];
        var json=new ObjectMapper();
        assertEquals("searchManagedManuals",callback.getToolDefinition().name());
        assertEquals("FORBIDDEN",json.readTree(callback.call("""
                {"environment":"private","query":"pool"}
                """)).path("status").asText());
        assertEquals("INVALID_QUERY",tool.search("uat","").status());
        verifyNoInteractions(catalog);
        when(catalog.search("uat","pool",5)).thenReturn(List.of(
                new ManualCatalog.Hit("pool-manual",17,"Connections",1,"Evidence",1.0)),List.of());
        var found=json.readTree(callback.call("""
                {"environment":"uat","query":"pool"}
                """));
        assertEquals("FOUND",found.path("status").asText());
        assertEquals(17,found.path("hits").get(0).path("version").asLong());
        assertEquals("NO_MATCH",tool.search("uat","pool").status());
    }
}
