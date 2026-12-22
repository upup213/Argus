package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.example.asset.ManualCatalog;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlertManualLookupTest {
    final ManualCatalog catalog=mock(ManualCatalog.class);
    final ObjectMapper json=new ObjectMapper();
    final AlertManualLookup.Binding binding=new AlertManualLookup.Binding("fixture","one","lab");

    @Test void rejectsUncertainScopeWithoutSearching() throws Exception {
        var lookup=new AlertManualLookup(new AlertManualLookup.Settings(List.of(binding)),catalog,json);
        assertEquals("unbound",lookup.find(json.readTree("""
                {"job":"fixture","instance":"other","environment":"lab"}
                """),"PoolFull","").status());
        var labels=json.readTree("""
                {"job":"fixture","instance":"one","environment":"other"}
                """);
        assertEquals("environment-mismatch",lookup.find(labels,"PoolFull","").status());
        var ambiguous=new AlertManualLookup(new AlertManualLookup.Settings(List.of(binding,
                new AlertManualLookup.Binding("fixture","one","other"))),catalog,json);
        assertEquals("ambiguous",ambiguous.find(labels,"PoolFull","").status());
        verifyNoInteractions(catalog);
    }

    @Test void tracesOnlyScopedReferencesAndLeavesLookupFailureNonFatal() throws Exception {
        var labels=json.readTree("""
                {"job":"fixture","instance":"one"}
                """);
        var lookup=new AlertManualLookup(new AlertManualLookup.Settings(List.of(binding)),catalog,json);
        when(catalog.search("lab","PoolFull metric",3))
                .thenReturn(List.of(new ManualCatalog.Hit("pool",7,"Pool",0,"private excerpt",1.0)))
                .thenReturn(List.of())
                .thenThrow(new IllegalStateException("fixture"));
        var hit=lookup.find(labels,"PoolFull","metric");
        assertEquals("found",hit.status());
        assertEquals("env=lab refs=pool@7#0",hit.references());
        assertTrue(hit.prompt().contains("private excerpt"));
        assertFalse(hit.references().contains("private excerpt"));
        assertEquals("no-match",lookup.find(labels,"PoolFull","metric").status());
        assertEquals("unavailable",lookup.find(labels,"PoolFull","metric").status());
    }
}
