package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.DatabaseDiagnosticsTools;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseSnapshotsTest {
    private final DatabaseDiagnosticsTools tools=new DatabaseDiagnosticsTools();
    private final ObjectMapper mapper=new ObjectMapper();

    @Test void unknownInstancesAndInvalidWindowsNeverConnect() {
        assertEquals("INVALID_SCOPE",tools.queryLongTransactions("not-configured").status());
        assertEquals("INVALID_SCOPE",tools.queryDatabaseLockWaits(null).status());
        tools.setInstances(Map.of("svc","db"));
        tools.setDatabases(Map.of("db",new DatabaseDiagnosticsTools.Target("host/invalid",3306,"lab","reader","private")));
        assertEquals("INVALID_CONFIG",tools.queryDatabaseLockWaits("svc").status());
        assertEquals("INVALID_SCOPE",tools.querySlowQueries("svc","bad","bad").status());
        assertEquals("INVALID_SCOPE",tools.querySlowQueries("svc","2026-12-01T00:00:00Z","2026-12-01T01:00:01Z").status());
    }

    @Test void formatsOnlyBoundedStructuredFindings() throws Exception {
        var row=new DatabaseDiagnosticsTools.Finding("MDL","seckill_order",42,30,0);
        var r=new DatabaseDiagnosticsTools.Result("OK","db",Instant.EPOCH.toString(),List.of(row));
        var step=new AgentTrace.Step(1,Instant.EPOCH,0,0,"db-locks","OK",2,mapper.writeValueAsString(r));
        var unknown=new AgentTrace.Step(2,Instant.EPOCH,0,0,"db-slow","UNAVAILABLE",2,"secret");
        var text=DatabaseSnapshots.describe(List.of(step,unknown),mapper);
        assertTrue(text.contains("30 个线程等待元数据锁"));
        assertTrue(text.contains("候选持锁线程 42"));
        assertFalse(text.contains("secret"));
    }
}
