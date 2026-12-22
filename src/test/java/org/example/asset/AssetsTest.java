package org.example.asset;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.example.config.AlertingDatabaseConfiguration;
import org.example.controller.ChatController;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.Instant;
import java.util.*;
import static org.example.asset.Assets.*;
import static org.example.asset.Assets.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class AssetsTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private AssetApi api(Assets assets) {
        request.addHeader("X-Asset-User", "reader");
        request.addHeader("X-Asset-Token", "fixture");
        return new AssetApi(assets, new AssetApi.Access(Map.of("reader",
                new AssetApi.Grant("fixture", Set.of("test"), false))), request);
    }

    @Test void permissions() {
        var api = api(null);
        assertThrows(ResponseStatusException.class, () -> api.authorize("prod", false));
        assertThrows(ResponseStatusException.class, () -> api.authorize("test", true));
        request.removeHeader("X-Asset-Token");
        assertThrows(ResponseStatusException.class, () -> api.authorize(null, false));
    }

    private Asset deployment(String id, String service, boolean enabled) {
        return new Asset(id, DEPLOYMENT, id, enabled, null, "h", service,
                new Labels("seckill", id, null), new Labels("seckill", id, "seckill-app"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named="ARGUS_ASSET_TEST",matches="jdbc:postgresql://localhost:[0-9]+/postgres")
    void lifecycle() throws Exception {
        try (var con = new DriverManagerDataSource(System.getenv("ARGUS_ASSET_TEST"), "argustest", "").getConnection()) {
            con.setAutoCommit(false);
            var ds = new SingleConnectionDataSource(con, true);
            var db = new JdbcTemplate(ds);
            String schema = "asset_test_" + UUID.randomUUID().toString().replace("-", "");
            db.execute("CREATE SCHEMA " + schema);
            db.execute("SET search_path TO " + schema);
            var init = new AlertingDatabaseConfiguration().alertingSchemaInitializer(ds);
            init.afterPropertiesSet();
            db.execute("DROP TABLE web_registry_disable, asset_error_revocation, asset_error_candidate, asset_error_dictionary, asset_revision");
            db.execute("INSERT INTO alert_events(id,event_key,fingerprint,alert_name,status,starts_at,first_received_at,last_received_at) VALUES(gen_random_uuid(),'a','f','a','firing',now(),now(),now())");
            init.afterPropertiesSet();
            init.afterPropertiesSet();
            assertEquals(1, db.queryForObject("SELECT count(*) FROM alert_events", Integer.class));
            var assets = new Assets(ds, new ObjectMapper());
            var api = api(assets);
            var svc = new Asset("s", SERVICE, "seckill", true, Set.of("秒杀系统"), null,null,null,null);
            for (String env : List.of("test","other")) assets.save(env,"admin",0,svc);
            assets.save("test","admin",0,new Asset("h",HOST,"fixture",true,null,null,null,null,null));
            assets.save("test","admin",0,new Asset("b",SERVICE,"other",true,null,null,null,null,null));
            assets.save("test","admin",0,new Asset("d",DEPLOYMENT,"d",true,null,"h","b",null,null));
            assertEquals(2,api.resolve("other",null,null).deployments().get(0).missing().size());
            String id = "seckill-01";
            long rev = assets.save("test","admin",0,deployment(id,"s",true));
            assets.save("test","admin",0,deployment("replica","s",true));
            assertEquals("AMBIGUOUS",assets.resolve(Set.of("test","other"),"seckill",null).status());
            assertEquals("UNKNOWN",api.resolve("unknown",null,null).status());
            assertEquals(api.resolve("seckill",null,null),api.resolve("秒杀系统",null,null));
            assertTrue(api.answer("秒杀系统").contains("service_name=seckill-app"));
            var chat = new ChatController();
            ReflectionTestUtils.setField(chat, "assetApi", api);
            ReflectionTestUtils.setField(chat, "sessionStore",
                    org.mockito.Mockito.mock(org.example.common.session.SessionStore.class));
            ReflectionTestUtils.setField(chat, "sessionMaxSize", 10);
            var question = new ChatController.ChatRequest();
            question.setQuestion("秒杀系统部署在哪？");
            assertEquals(api.answer("秒杀系统"), chat.chat(question).getBody().getData().getAnswer());
            assertNotNull(chat.chatStream(question));
            var before = db.queryForObject("SELECT clock_timestamp()",java.sql.Timestamp.class).toInstant();
            // Windows can assign consecutive statements the same clock tick.
            while (!db.queryForObject("SELECT clock_timestamp() > ?", Boolean.class,
                    java.sql.Timestamp.from(before))) Thread.sleep(2);
            long off = assets.save("test","admin",rev,deployment(id,"s",false));
            assertEquals(1,api.resolve("seckill",null,null).deployments().size());
            assertEquals(2,api.resolve("seckill",null,before).deployments().size());
            assertThrows(ResponseStatusException.class,()->assets.save("test","admin",rev,deployment(id,"s",true)));
            assets.save("test","admin",off,deployment(id,"s",true));
            assertEquals(2,api.resolve("seckill",null,null).deployments().size());
            assertEquals(2,db.queryForObject("SELECT count(*) FROM asset_revision WHERE actor='admin' AND previous IS NOT NULL",Integer.class));
            assets.save("test","admin",0,new Asset("h2",HOST,"middleware",true,null,null,null,null,null));
            var edge = new Asset("e",DEPENDENCY,"database",true,null,null,"s",null,null,"b");
            var candidate = assets.submit("test","importer",new Draft("manifest:release-01",0,edge));
            assertTrue(assets.dependencies("test","s",null).isEmpty());
            assertThrows(ResponseStatusException.class, () -> assets.review("other",candidate,"admin",true));
            assets.review("test",candidate,"admin",true);
            assertEquals("APPROVED",assets.candidates("test").get(0).decision());
            assertThrows(ResponseStatusException.class, () -> assets.review("test",candidate,"admin",false));
            assertEquals("h", assets.dependencies("test","s",null).get(0).targetDeployment().deployments().get(0).host().id());
            var migrated = new Asset("d",DEPLOYMENT,"d",true,null,"h2","b",null,null);
            var beforeMigration = db.queryForObject("SELECT clock_timestamp()",java.sql.Timestamp.class).toInstant();
            while (!db.queryForObject("SELECT clock_timestamp() > ?", Boolean.class,
                    java.sql.Timestamp.from(beforeMigration))) Thread.sleep(2);
            assets.save("test","admin",assets.list("test",null).get("d").revision(),migrated);
            assertEquals("h2", assets.dependencies("test","s",null).get(0).targetDeployment().deployments().get(0).host().id());
            assertEquals("h", assets.dependencies("test","s",beforeMigration).get(0).targetDeployment().deployments().get(0).host().id());
            var stale = assets.submit("test","importer",new Draft("prometheus:snapshot-01",0,migrated));
            assertThrows(ResponseStatusException.class, () -> assets.review("test",stale,"admin",true));
            assets.review("test",stale,"admin",false);
            assertEquals("REJECTED",assets.candidates("test").stream().filter(c -> c.id().equals(stale)).findFirst().orElseThrow().decision());
            con.rollback();
            db.execute("DROP SCHEMA " + schema + " CASCADE");
            con.commit();
        }
    }
}
