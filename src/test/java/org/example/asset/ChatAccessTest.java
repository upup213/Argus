package org.example.asset;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatAccessTest {
    @Test void revocationDeniesReadsAndTokenRotationRejectsNextRequest() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-Asset-User", "actor");
        request.addHeader("X-Asset-Token", "fixture-token");
        var users = new HashMap<>(Map.of("actor", new AssetApi.Grant("fixture-token", Set.of("lab"), false, true)));
        var assets = mock(Assets.class);
        var api = new AssetApi(assets, new AssetApi.Access(users), request);
        var chat = api.chatAccess();
        assertEquals("actor", chat.actor());
        assertThrows(ResponseStatusException.class, () -> chat.find("cache", "shadow", true));
        users.put("actor", new AssetApi.Grant("fixture-token", Set.of("lab"), false, false));
        assertThrows(ResponseStatusException.class, () -> chat.pinned("lab", "cache", "redis-1", true));
        users.put("actor", new AssetApi.Grant("rotated-token", Set.of("lab"), false, true));
        assertThrows(ResponseStatusException.class, api::chatAccess);
        verifyNoInteractions(assets);
    }
}
