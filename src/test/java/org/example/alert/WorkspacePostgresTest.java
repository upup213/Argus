package org.example.alert;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.asset.*;
import org.example.config.AlertingDatabaseConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class WorkspacePostgresTest {
    @Test
    @EnabledIfEnvironmentVariable(named="ARGUS_ASSET_TEST",matches="jdbc:postgresql://localhost:[0-9]+/postgres")
    void scopedReportAndReviewLifecycle() throws Exception {
        try (var conn = new DriverManagerDataSource(System.getenv("ARGUS_ASSET_TEST"),"argustest","").getConnection()) {
            conn.setAutoCommit(false);
            var ds = new SingleConnectionDataSource(conn,true);
            var db = new JdbcTemplate(ds);
            String schema = "workspace_" + UUID.randomUUID().toString().replace("-","");
            db.execute("create schema "+schema);
            db.execute("set search_path to "+schema);
            new AlertingDatabaseConfiguration().alertingSchemaInitializer(ds).afterPropertiesSet();
            var mapper = new ObjectMapper();
            var repo = new AlertEventRepository(db,mapper,new DataSourceTransactionManager(ds));
            var assets = new Assets(ds,mapper);
            var request = new MockHttpServletRequest();
            request.addHeader("X-Asset-User","reader");
            request.addHeader("X-Asset-Token","fixture");
            var access = new AssetApi(assets,new AssetApi.Access(Map.of("reader",
                    new AssetApi.Grant("fixture",Set.of("lab"),false))),request);
            var api = new WorkspaceApi(access,db,new IncidentService(db,repo,mapper),repo);
            var root = UUID.randomUUID();
            var member = UUID.randomUUID();
            var outside = UUID.randomUUID();
            for(var id:List.of(root,member,outside)) {
                db.update("""
                        insert into alert_events(id,event_key,fingerprint,alert_name,status,starts_at,
                            first_received_at,last_received_at,labels,analysis_status,analysis_report)
                        values(?,?,'fixture','sample','resolved',now(),now(),now(),
                            jsonb_build_object('environment',?::text,'service','example'),'succeeded',?)
                        """,id,id.toString(),id.equals(outside)?"other":"lab","result\npassword=hidden");
                if(!id.equals(root)) db.update("insert into incident_members(event_id,root_id) values(?,?)",id,root);
            }
            assertEquals(2,api.list("lab").size());
            var result = api.detail("lab",root);
            assertTrue(result.get("report").toString().contains("result"));
            assertFalse(result.get("report").toString().contains("hidden"));
            assertTrue(result.get("related").toString().contains(member.toString()));
            assertFalse(result.get("related").toString().contains(outside.toString()));
            assertThrows(ResponseStatusException.class,()->api.summary("lab",outside));
            db.update("""
                    insert into incident_history(root_id,version,actor,reason,action,cause)
                    values(?,1,'reviewer','review','CONFIRM','fixture')
                    """,root);
            assertEquals("fixture",api.experience("lab").get(0).get("cause"));
            db.update("insert into incident_history(root_id,version,actor,reason,action) values(?,2,'reviewer','withdraw','REVOKE')",root);
            assertTrue(api.experience("lab").isEmpty());

            var full = new AssetApi.Grant("fixture",Set.of("lab"),true,true);
            var writers = new AssetApi(assets,new AssetApi.Access(Map.of("author",full,"reviewer",full,"admin",full)),request);
            var policy = new WorkspacePolicy(db,mapper);
            org.springframework.test.util.ReflectionTestUtils.setField(writers,"policy",policy);
            org.springframework.test.util.ReflectionTestUtils.setField(writers,"admins","admin");
            var svc = new IncidentService(db,repo,mapper);
            var manager = new WorkspaceManagement(writers,db,svc,mapper,Optional.empty());
            java.util.function.Consumer<String> as = user -> {
                request.removeHeader("X-Asset-User");request.addHeader("X-Asset-User",user);
            };
            as.accept("author");
            assertThrows(ResponseStatusException.class,writers::users);
            var draft = new WorkspaceManagement.Draft(2,"CONFIRM","checked","Timeout","infra","slow","fix","verify");
            var proposal=manager.propose("lab",root,draft);
            assertThrows(ResponseStatusException.class,()->manager.review("lab",proposal,true));
            as.accept("reviewer");
            manager.review("lab",proposal,true);
            assertThrows(ResponseStatusException.class,()->manager.review("lab",proposal,true));
            assertEquals(3,manager.state("lab",root).get("version"));
            as.accept("admin");
            assertEquals(2,writers.users().size());
            var update=new WorkspacePolicy.Revision<>(0,new WorkspacePolicy.Rights(Set.of("lab"),false,false,true));
            writers.adjust("author",update);
            assertThrows(ResponseStatusException.class,()->writers.adjust("author",update));
            assertThrows(ResponseStatusException.class,()->writers.adjust("admin",update));
            as.accept("author");
            assertThrows(ResponseStatusException.class,()->writers.requireWriter("lab"));
            assertThrows(ResponseStatusException.class,()->writers.chatAccess().find("svc","lab",true));

            var initial = new Assets.Asset("svc",Assets.Kind.SERVICE,"original",true,null,null,null,null,null);
            long v = assets.save("lab","writer",0,initial);
            assets.save("lab","writer",v,new Assets.Asset("svc",Assets.Kind.SERVICE,"changed",true,null,null,null,null,null));
            var restore = assets.restoreDraft("lab","svc",v);
            var host = new Assets.Asset("host",Assets.Kind.HOST,"host",true,null,null,null,null,null);
            var ids = assets.submitBatch("lab","writer",List.of(restore,new Assets.Draft("manifest:host",0,host)));
            assertEquals("changed",assets.list("lab",null).get("svc").asset().name());
            assertEquals(2,assets.reviewBatch("lab",ids,"reviewer",true).size());
            assertEquals("original",assets.list("lab",null).get("svc").asset().name());
            conn.rollback();
        }
    }
}
