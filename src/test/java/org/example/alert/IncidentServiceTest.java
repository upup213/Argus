package org.example.alert;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class IncidentServiceTest {
    private final List<IncidentService.Case> cases=List.of(new IncidentService.Case(
            UUID.randomUUID(),2,"TimeoutError","连接耗尽","等待数增加","释放连接","等待归零"));

    @Test void conflictDoesNotRecommendHistoricalRemedy() {
        String report=IncidentService.appendix(cases,Set.of("ValueError"));
        assertTrue(report.contains("冲突"));
        assertFalse(report.contains("释放连接"));
    }

    @Test void matchRetainsSourceAndUncertainty() {
        String report=IncidentService.appendix(cases,Set.of("TimeoutError"));
        assertTrue(report.contains(cases.get(0).id()+" v2"));
        assertTrue(report.contains("根因待验证"));
        assertTrue(report.contains("释放连接"));
    }

    @Test void noEvidenceOrNoHistory() {
        assertFalse(IncidentService.appendix(cases,Set.of()).contains("连接耗尽"));
        assertEquals("",IncidentService.appendix(List.of(),Set.of("TimeoutError")));
    }
}
