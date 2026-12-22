package org.example.alert;

import java.util.*;
import org.example.asset.AssetApi;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkspaceApiTest {
    @Test void reportsRemoveSensitiveLinesAndNetworkDetails() {
        String text = WorkspaceApi.redact("正常结论\nAuthorization: Bearer unsafe\n10.1.1.2:123 https://user:pw@internal/a user@example.com\n密码=private");
        assertTrue(text.contains("正常结论"));
        for (String secret : List.of("unsafe","10.1","internal","user","private"))
            assertFalse(text.contains(secret));
    }
    @Test void selectionSurvivesAsyncHandoff() {
        var req = new MockHttpServletRequest();
        req.addHeader("X-Asset-User","reader");
        req.addHeader("X-Asset-Token","secret");
        req.addHeader("X-Asset-Environment","dev");
        var grant = new AssetApi.Grant("secret", Set.of("dev","lab"),false);
        var assets = new AssetApi(null,new AssetApi.Access(Map.of("reader",grant)),req);
        var context = assets.chatAccess();
        req.removeHeader("X-Asset-Environment");
        context.requireEnvironmentRead("dev");
        assertThrows(ResponseStatusException.class,()->context.requireEnvironmentRead("lab"));
    }
    @Test void scopeCheckedBeforeQueryAndDetail() {
        var req = new MockHttpServletRequest();
        req.addHeader("X-Asset-User","reader");
        req.addHeader("X-Asset-Token","secret");
        var grant = new AssetApi.Grant("secret", Set.of("dev"),false);
        var assets = new AssetApi(null,new AssetApi.Access(Map.of("reader",grant)),req);
        var db = mock(JdbcTemplate.class);
        var incidents = mock(IncidentService.class);
        var api = new WorkspaceApi(assets,db,incidents,null);
        assertFalse(assets.profile("model").toString().contains("secret"));
        assertThrows(ResponseStatusException.class,()->api.list("prod"));
        assertThrows(ResponseStatusException.class,()->api.detail("prod",UUID.randomUUID()));
        verifyNoInteractions(db);
        assertEquals(404,assertThrows(ResponseStatusException.class,
                ()->api.detail("dev",UUID.randomUUID())).getStatusCode().value());
        verifyNoInteractions(incidents);
    }
}
