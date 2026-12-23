package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FeishuQueueTest {
    @Test void noticeExplainsEventNumberAndKeepsOneCopyableCommand() throws Exception {
        var repo=org.mockito.Mockito.mock(AlertEventRepository.class);
        var tx=org.mockito.Mockito.mock(org.springframework.transaction.PlatformTransactionManager.class);
        var id=UUID.randomUUID();
        var start=Instant.parse("2026-12-23T06:47:35Z");
        for (String phase : List.of("firing","analysis","failed","resolved")) {
            boolean done=phase.equals("resolved");
            var e=new AlertEventRepository.AlertEventView(id,"fp","ExampleHeapDrill",
                    done?"resolved":"firing","warning",start,done?start.plusSeconds(120):null,
                    "{\"instance\":\"seckill-01\",\"drill\":\"true\"}","{\"summary\":\"secret\"}",
                    1,start,start,phase.equals("failed")?"dead":"succeeded",1,"secret","secret");
            String kind=phase.equals("failed")?"analysis":phase;
            for (String base : List.of("", "https://example.org/")) {
                var queue=new FeishuQueue(null,null,repo,null,new ObjectMapper(),tx,"oc_test","","",base);
                String body=queue.notice(e,kind,false);
                assertTrue(body.contains("告警事件编号"));
                assertTrue(body.endsWith("在群里 @机器人，粘贴并发送下一行。\nargus 证据 "+id));
                assertEquals(1,body.lines().filter(line->line.startsWith("argus 证据 ")).count());
                assertEquals(!base.isEmpty(),body.contains("事件详情 https://example.org/api/incidents/"+id));
                assertFalse(body.contains("secret"));
                if (done) {
                    assertTrue(body.contains("演练规则 ExampleHeapDrill"));
                    assertTrue(body.contains("本次演练已结束"));
                    assertFalse(body.contains("复核业务成功率"));
                }
            }
        }
    }

    @Test void referencesStaySeparateFromLiveEvidence() {
        var steps = List.of(
                new AgentTrace.Step(1,Instant.EPOCH,1,1,"executor","OK",5,"queryInternalDocs ref=loop.md#0"),
                new AgentTrace.Step(2,Instant.EPOCH,1,2,"executor","OK",5,"recallIncidentReferences cases=1"),
                new AgentTrace.Step(3,Instant.EPOCH,1,3,"executor","EMPTY",5,"recallIncidentReferences cases=0"),
                new AgentTrace.Step(4,Instant.EPOCH,1,4,"executor","OK",5,"recallIncidentReferences cases=1 secret"),
                new AgentTrace.Step(5,Instant.EPOCH,1,5,"executor","TIMEOUT",5,"queryInternalDocs ref=none"));
        assertTrue(IncidentEvidence.chain(steps,new ObjectMapper()).isEmpty());
        assertEquals(List.of("内部文档已命中","历史案例命中 1 条，当前根因待验证","历史案例未命中",
                "历史案例查询不可用","内部文档检索不可用"),steps.stream().map(IncidentEvidence::reference).toList());
    }

    @Test void legacyEvidenceExportsOnlyCounts() {
        assertEquals("OK metric=HTTP_RPS samples=61", IncidentEvidence.summary(new AgentTrace.Step(
                1,Instant.EPOCH,1,1,"HTTP_RPS","OK",5,"E2 OK n=61 promql=private")));
        assertEquals("日志 EMPTY · rows=0", IncidentEvidence.summary(new AgentTrace.Step(
                2,Instant.EPOCH,1,2,"LOGS","EMPTY",5,"E3 EMPTY rows=0 scope=instance")));
        assertEquals("", IncidentEvidence.summary(new AgentTrace.Step(
                3,Instant.EPOCH,1,2,"private","OK",5,"E2 OK n=61")));
    }

    @Test void translatesMeasurementsWithoutExportingPayloads() {
        assertEquals("订单查询 最低 0.00 次/秒 最高 12.50 次/秒 末值 10.00 次/秒",
                IncidentEvidence.readable(IncidentEvidence.safeStep("OK",
                        "queryMetricRange metric=ORDER_RPS samples=61 min=0 max=12.5 last=10")));
        assertEquals("日志命中 SQLTransientConnectionException，获取数据库连接超时",
                IncidentEvidence.readable(IncidentEvidence.safeStep("OK","queryLogs rows=12 HIKARI_TIMEOUT")));
        assertEquals("查询 OK",IncidentEvidence.safeStep("OK","queryLogs rows=12 HIKARI_TIMEOUT secret"));
        assertEquals("5.5%", IncidentEvidence.valueText("HTTP_5XX_RATIO",0.055));
        assertEquals("25.00 毫秒", IncidentEvidence.valueText("REDIS_SECONDS",0.025));
        assertEquals("",FeishuQueue.observed("ORDER_RPS","1 secret"));
        assertEquals("",FeishuQueue.observed("ORDER_RPS","1e999"));
        assertTrue(IncidentEvidence.readable("日志 EMPTY · rows=0").contains("不能排除"));
    }

    @Test void exportsOnlyValidatedAvailabilityCounts() {
        String detail = "queryDeploymentAvailability successful=2 samples=3";
        assertEquals("Prometheus 抓取状态：2/3 个样本抓取成功。", IncidentEvidence.readable(IncidentEvidence.safeStep("OK",detail)));
        assertEquals("查询 OK", IncidentEvidence.safeStep("OK", "queryDeploymentAvailability successful=9 samples=3"));
        assertEquals("查询 EMPTY", IncidentEvidence.safeStep("EMPTY",detail));
    }

    @Test void privacy() {
        assertEquals("查询 OK",IncidentEvidence.safeStep("OK","queryLogs rows=1 password=secret"));
        assertEquals("日志 OK · rows=3",IncidentEvidence.safeStep("OK","queryLogsByTraceId rows=3"));
        assertTrue(IncidentEvidence.safeStep("OK","queryMetricRange metric=PENDING samples=2 max=1.0").contains("PENDING"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named="ARGUS_TEST_JDBC",matches="jdbc:postgresql://127.0.0.1:[0-9]+/argus_feishu_test")
    void deliveryAndReview() throws Exception {
        var ds=new DriverManagerDataSource(System.getenv("ARGUS_TEST_JDBC"),"argus",System.getenv("ARGUS_TEST_PASSWORD"));
        new ResourceDatabasePopulator(new ClassPathResource("db/alert-events-schema.sql")).execute(ds);
        var db=new JdbcTemplate(ds);
        var tx=new DataSourceTransactionManager(ds);
        var mapper=new ObjectMapper();
        var repo=new AlertEventRepository(db,mapper,tx);
        var incidents=new IncidentService(db,repo,mapper);
        String nonce=UUID.randomUUID().toString(), chat="oc_"+nonce;
        var q=new FeishuQueue(db,incidents,repo,null,mapper,tx,chat,"ou_reader","ou_reviewer","");
        q.register();
        var e=new AlertEvent(nonce,nonce,"TestAlert","firing","warning",Instant.now(),null,
                Map.of("job","test","environment","isolated"),Map.of("summary","secret"),null,null);
        var id=repo.upsert(e,true).id();
        repo.upsert(e,true);
        List<String> ids=new ArrayList<>(), bodies=new ArrayList<>();
        q.tick((key,body)->{ids.add(key);return false;});
        db.update("update alert_events set status='resolved',analysis_status='succeeded',analysis_report='secret' where id=?",id);
        db.update("update feishu_outbox set due=now() where event_id=?",id);
        FeishuQueue.Send send=(key,body)->{ids.add(key); bodies.add(body); return true;};
        for(int i=0;i<4;i++) q.tick(send);
        assertEquals(3,bodies.size());
        assertEquals(ids.get(0),ids.get(1));
        assertTrue(bodies.stream().allMatch(s->s.contains("已恢复") && !s.contains("secret")));
        assertTrue(bodies.get(0).contains("补发"));
        String cmd="argus 确认 "+id+" 0 依据|TimeoutError|原因|条件|处置|验证";
        q.handle(chat,"ou_reader",nonce+"1",cmd);
        q.handle("other","ou_reviewer",nonce+"2",cmd);
        assertEquals(0,incidents.detail(id).get("version"));
        q.handle(chat,"ou_reviewer",nonce+"3",cmd);
        q.handle(chat,"ou_reviewer",nonce+"3",cmd);
        q.handle(chat,"ou_reviewer",nonce+"4",cmd);
        assertEquals(1,incidents.detail(id).get("version"));
        assertEquals(2,db.queryForObject("select count(*) from feishu_actions where event_id=? and outcome='denied'",Integer.class,id));
        String copied=bodies.get(2).lines().reduce((a,b)->b).orElseThrow();
        assertEquals("argus 证据 "+id,copied);
        assertTrue(bodies.get(2).contains("复核业务成功率"));
        q.handle(chat,"ou_reader",nonce+"5",copied);
        q.tick(send);
        q.tick(send);
        q.tick(send);
        assertEquals(6,bodies.size());
        assertTrue(bodies.get(5).contains("告警事件编号 "+id));
        assertTrue(bodies.get(5).contains("复盘主事件编号"));
        assertTrue(bodies.get(5).contains("版本 1"));
    }
}
