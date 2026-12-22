package org.example.uat;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.fasterxml.jackson.databind.*;
import org.example.asset.*;
import org.example.common.GlobalExceptionHandler;
import org.example.common.TraceIdFilter;
import org.example.common.session.*;
import org.example.config.*;
import org.example.controller.ChatController;
import org.example.controller.WebFocus;
import org.example.controller.WebIntentClassifier;
import org.example.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.web.servlet.*;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import javax.sql.DataSource;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.mockito.Mockito.*;

/** Real Tomcat HTTP and real PostgreSQL, with external model services replaced by counters. */
@EnabledIfEnvironmentVariable(named="ARGUS_UAT_JDBC", matches="jdbc:postgresql://localhost:[0-9]+/argus_uat")
public class AssetHttpAcceptanceTest {
    @Configuration(proxyBeanMethods=false)
    @EnableWebMvc @EnableTransactionManagement @EnableConfigurationProperties
    @Import({ServletWebServerFactoryAutoConfiguration.class,DispatcherServletAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class,Assets.class,AssetApi.class,ChatController.class,WebFocus.class,WebIntentClassifier.class,
            org.example.agent.tool.OfficialDocsSearchTool.class,
            ManualCatalog.class,ManualApi.class,ManualVectors.class,DocumentChunkConfig.class,
            AlertingDatabaseConfiguration.class,ApiKeyAuthFilter.class,GlobalExceptionHandler.class,TraceIdFilter.class})
    static class Harness {
        @Bean DocumentChunkService documentChunkService(){
            var service=spy(new DocumentChunkService());
            doThrow(new IllegalStateException("test index failure")).when(service)
                    .chunkDocument(eq("indexfailurefixture"),anyString());
            return service;
        }
        @Bean static org.springframework.context.support.PropertySourcesPlaceholderConfigurer placeholders(){return new org.springframework.context.support.PropertySourcesPlaceholderConfigurer();}
        @Bean ObjectMapper objectMapper(){return new ObjectMapper().findAndRegisterModules().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);}
        @Bean SessionStore sessionStore(){return new InMemorySessionStore();}
        @Bean ThreadPoolTaskExecutor sseExecutor(){var e=new ThreadPoolTaskExecutor();e.setCorePoolSize(1);return e;}
    }
    interface Work { void run() throws Exception; }
    final ObjectMapper json=new ObjectMapper().findAndRegisterModules();
    final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    final String key=UUID.randomUUID().toString(), password=UUID.randomUUID().toString();
    final Map<String,String> tokens=new HashMap<>();
    final List<Map<String,Object>> cases=new ArrayList<>();
    final List<Map<String,Object>> requests=Collections.synchronizedList(new ArrayList<>());
    final List<Map<String,Object>> traces=Collections.synchronizedList(new ArrayList<>());
    ServletWebServerApplicationContext context;
    JdbcTemplate db;
    String base;
    String jdbcUrl=System.getenv("ARGUS_UAT_JDBC");
    String currentCase="SETUP";
    com.sun.net.httpserver.HttpServer embedding;
    String vectorRevision="fixture-v1";
    boolean realEmbedding;
    final List<String> embedded=Collections.synchronizedList(new ArrayList<>());
    Path evidence=Path.of(System.getenv("ARGUS_UAT_EVIDENCE"));
    Map<String,Object> options(boolean enabled, boolean users){
        Map<String,Object> p=new HashMap<>();
        p.put("spring.config.location","optional:file:./__argus_uat_no_config__.properties");
        p.put("server.address","127.0.0.1"); p.put("server.port",0);
        p.put("security.api-key",key); p.put("session.max-size",1000); p.put("session.ttl","24h");
        p.put("alerting.enabled",enabled);p.put("alerting.database.url",jdbcUrl);
        p.put("alerting.database.username","argustest");p.put("alerting.database.password",password);
        p.put("logging.level.root","OFF");p.put("spring.main.banner-mode","off");
        p.put("argus.observability.request-evidence",true);
        p.put("logging.level.org.example.common.RequestEvidence","INFO");
        p.put("argus.manuals.vector.environments",realEmbedding?"real-vector,vector-shadow":"vector-uat");
        p.put("argus.manuals.vector.port",realEmbedding?11434:embedding.getAddress().getPort());
        p.put("argus.manuals.vector.model",realEmbedding?"all-minilm:22m":"manual-fixture");
        p.put("argus.manuals.vector.revision",realEmbedding?System.getenv("ARGUS_UAT_OLLAMA_DIGEST"):vectorRevision);
        p.put("argus.manuals.vector.dimension",realEmbedding?384:3);
        if(users) for(String user:List.of("writer-a","reader-a","reader-ab","initializer","vector-writer","real-vector-writer","vector-shadow-writer")){
            String prefix="argus.assets.users."+user+".";
            p.put(prefix+"token",tokens.computeIfAbsent(user,u->UUID.randomUUID().toString()));
            p.put(prefix+"environments",user.equals("real-vector-writer")?"real-vector":
                    user.equals("vector-shadow-writer")?"vector-shadow":user.equals("vector-writer")?"vector-uat":
                    user.equals("reader-ab")||user.equals("initializer")?"uat-a,uat-b":"uat-a");
            p.put(prefix+"writer",Set.of("writer-a","initializer","vector-writer","real-vector-writer","vector-shadow-writer").contains(user));
        }
        return p;
    }
    void start(boolean enabled,boolean users){
        SpringApplication app=new SpringApplication(Harness.class);
        app.addInitializers(c->{
            var factory=c.getBeanFactory();
            factory.registerSingleton("aiOpsService",mock(AiOpsService.class));
            factory.registerSingleton("chatService",mock(ChatService.class));
            factory.registerSingleton("standardChatModel",mock(DashScopeChatModel.class));
            factory.registerSingleton("aiOpsChatModel",mock(DashScopeChatModel.class));
        });
        app.setDefaultProperties(options(enabled,users));
        context=(ServletWebServerApplicationContext)app.run("--security.api-key="+key,"--server.address=127.0.0.1","--server.port=0");
        require(key.equals(org.springframework.test.util.ReflectionTestUtils.getField(context.getBean(ApiKeyAuthFilter.class),"apiKey")),"harness API key binding failed");
        base="http://localhost:"+context.getWebServer().getPort();
        db=enabled?new JdbcTemplate(context.getBean(DataSource.class)):null;
    }
    void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    void runCase(String id, Work work){
        if ("DB-07".equals(id) && Boolean.parseBoolean(System.getenv("ARGUS_UAT_NO_FAULT_INJECTION"))) return;
        currentCase=id;String time=Instant.now().toString();String result="PASS",detail="all assertions passed";
        try{work.run();}catch(Throwable e){result="FAIL";detail=e.getClass().getSimpleName()+" "+e.getMessage();}
        cases.add(Map.of("id",id,"time",time,"result",result,"detail",detail,"environment","local-isolated","evidence","requests.jsonl"));
    }
    HttpResponse<String> call(String method,String path,String user,Object body,int expected) throws Exception {
        return callWith(method,path,user,body,expected,true,null);
    }
    HttpResponse<String> callWith(String method,String path,String user,Object body,int expected,boolean api,String tokenOverride) throws Exception {
        String rid="uat-"+UUID.randomUUID();
        var b=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(currentCase.equals("DB-07")?65:15)).header("X-Trace-Id",rid);
        if(api)b.header("X-API-Key",key);
        if(user!=null){b.header("X-Asset-User",user);if(!"MISSING".equals(tokenOverride))b.header("X-Asset-Token",tokenOverride==null?tokens.getOrDefault(user,"invalid"):tokenOverride);}
        String payload=body==null?"":body instanceof String?(String)body:json.writeValueAsString(body);
        b.method(method,payload.isEmpty()?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(payload));
        if(!payload.isEmpty())b.header("Content-Type","application/json; charset=UTF-8");
        long begin=System.nanoTime();var response=http.send(b.build(),HttpResponse.BodyHandlers.ofString());
        Map<String,Object> row=new LinkedHashMap<>();row.put("case",currentCase);row.put("time",Instant.now().toString());row.put("request_id",rid);
        row.put("method",method);row.put("path",path);row.put("actor",user==null?"anonymous":user);row.put("body",payload);
        row.put("status",response.statusCode());row.put("expected",expected);row.put("response",response.body());row.put("elapsed_ms",(System.nanoTime()-begin)/1000000);requests.add(row);
        if(path.startsWith("/api/chat")&&!path.contains("session")){
            int model=0,diagnostic=mockingDetails(context.getBean(AiOpsService.class)).getInvocations().size();
            for(String name:List.of("standardChatModel","aiOpsChatModel"))model+=mockingDetails(context.getBean(name)).getInvocations().size();
            int chatService=mockingDetails(context.getBean(ChatService.class)).getInvocations().size();
            traces.add(Map.of("case",currentCase,"request_id",rid,"model_calls",model,"aiops_service_calls",diagnostic,"chat_service_calls",chatService,"response_status",response.statusCode()));
        }
        require(response.statusCode()==expected,"expected HTTP "+expected+" actual "+response.statusCode()+" "+response.body());
        return response;
    }
    JsonNode node(HttpResponse<String> r)throws Exception{return json.readTree(r.body());}
    String resolve(String name,String env){return "/api/assets/resolve?name="+URLEncoder.encode(name,java.nio.charset.StandardCharsets.UTF_8)+(env==null?"":"&env="+env);}
    JsonNode resolved(String name,String env,String user)throws Exception{return node(call("GET",resolve(name,env),user,null,200));}
    Map<String,Object> asset(String id,String kind){var m=new LinkedHashMap<String,Object>();m.put("id",id);m.put("kind",kind);m.put("name",id);m.put("active",true);return m;}
    Map<String,Object> host=asset("host-test","HOST"),svc=asset("svc-seckill","SERVICE"),other=asset("svc-other","SERVICE");
    Map<String,Object> a=asset("replica-a","DEPLOYMENT"),b=asset("replica-b","DEPLOYMENT");
    long save(String env,String user,Map<String,Object> body,long expected)throws Exception{return node(call("PUT","/api/assets?env="+env+"&expected="+expected,user,body,200)).asLong();}
    long revision(String id)throws Exception{return node(call("GET","/api/assets?env=uat-a","reader-a",null,200)).get(id).get("revision").asLong();}
    long count(){return db.queryForObject("select count(*) from asset_revision",Long.class);}
    void toggle(Map<String,Object> obj,boolean active)throws Exception{obj.put("active",active);save("uat-a","writer-a",obj,revision((String)obj.get("id")));}
    void fixture()throws Exception{
        host.put("name","虚构验收主机");svc.put("name","seckill");svc.put("aliases",List.of("秒杀系统"));other.put("name","other");
        save("uat-a","writer-a",host,0);save("uat-a","writer-a",svc,0);save("uat-a","writer-a",other,0);
        for(var d:List.of(a,b)){d.put("host","host-test");d.put("service","svc-seckill");}
        a.put("prometheus",Map.of("job","seckill","instance","uat-instance-a"));a.put("loki",Map.of("job","seckill","instance","uat-instance-a","serviceName","seckill-app"));
        save("uat-a","writer-a",a,0);save("uat-a","writer-a",b,0);
        var o=asset("other-a","DEPLOYMENT");o.put("host","host-test");o.put("service","svc-other");save("uat-a","writer-a",o,0);
        var hidden=new LinkedHashMap<>(svc);hidden.put("aliases",List.of("秒杀系统","仅隐藏环境"));save("uat-b","initializer",hidden,0);
    }
    @Test void acceptance()throws Exception{
        Files.createDirectories(evidence);
        embedding=com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        embedding.createContext("/api/embed",exchange -> {
            try (exchange) {
                var input=json.readTree(exchange.getRequestBody()).path("input");
                var vectors=new ArrayList<List<Integer>>();
                for (var value:input) {
                    String content=value.asText();
                    embedded.add(content);
                    vectors.add(content.contains("badembeddingfixture") ? List.of(0,0,0)
                            : content.contains("secondconcept") ? List.of(0,1,0)
                            : content.contains("unrelatedfixture") ? List.of(0,0,1) : List.of(1,0,0));
                }
                byte[] output=json.writeValueAsBytes(Map.of("embeddings",vectors));
                exchange.sendResponseHeaders(200,output.length);
                exchange.getResponseBody().write(output);
            }
        });
        embedding.start();
        try{
            start(true,true);
            runCase("DB-01",()->{require(db.queryForObject("select count(*) from pg_indexes where tablename='asset_revision'",Integer.class)>=2,"asset indexes absent");context.close();start(true,true);require(count()==0,"empty database");});
            runCase("DB-02",()->{
                context.close();String schema="upgrade_"+UUID.randomUUID().toString().replace("-","");String original=jdbcUrl;
                var owner=new JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource(original,"argustest",""));owner.execute("CREATE SCHEMA "+schema);
                jdbcUrl=original+"?currentSchema="+schema;
                try{
                    var source=new org.springframework.jdbc.datasource.DriverManagerDataSource(jdbcUrl,"argustest","");
                    new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(new org.springframework.core.io.FileSystemResource(System.getenv("ARGUS_UAT_LEGACY_SCHEMA"))).execute(source);
                    var oldDb=new JdbcTemplate(source);
                    oldDb.execute("INSERT INTO alert_events(id,event_key,fingerprint,alert_name,status,starts_at,first_received_at,last_received_at,labels,annotations,analysis_report) VALUES('00000000-0000-0000-0000-000000000051','legacy-51','fixture-fp','LegacySentinel','firing',now(),now(),now(),'{\"environment\":\"uat-a\"}','{\"summary\":\"migration sentinel\"}','preserve this report')");
                    String before=oldDb.queryForObject("select row_to_json(t)::text from alert_events t",String.class);
                    start(true,true);String after=db.queryForObject("select row_to_json(t)::text from alert_events t",String.class);
                    require(json.readTree(before).equals(json.readTree(after)),"legacy event content changed");
                    require(db.queryForObject("select count(*) from alert_events",Integer.class)==1,"legacy row count changed");
                    save("uat-a","writer-a",asset("upgrade-host","HOST"),0);
                    require(node(call("GET","/api/assets?env=uat-a","reader-a",null,200)).has("upgrade-host"),"assets unavailable after migration");
                    new AlertingDatabaseConfiguration().alertingSchemaInitializer(context.getBean(DataSource.class)).afterPropertiesSet();
                    require(before.equals(db.queryForObject("select row_to_json(t)::text from alert_events t",String.class)),"repeat initializer changed event");
                    String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(System.getenv("ARGUS_UAT_LEGACY_SCHEMA")))));
                    Files.writeString(evidence.resolve("migration.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of("legacy_schema_sha256",hash,"event_before",json.readTree(before),"event_after",json.readTree(after),"rows_before",1,"rows_after",1,"asset_after_upgrade",true,"schema",schema)));
                }finally{if(context!=null)context.close();jdbcUrl=original;start(true,true);}
            });
            fixture();
            runCase("KB-01", () -> {
                var path = "/api/manuals/pool-runbook";
                var draft = path+"/versions?env=uat-a";
                var active = path+"?env=uat-a";
                var change = path+"/active?env=uat-a";
                var v1 = Map.of("title","Connection pool", "markdown","first edition");
                var v2 = Map.of("title","Connection pool", "markdown","second edition");
                call("POST",draft,"reader-a",v1,403);
                long first = node(call("POST",draft,"writer-a",v1,200)).asLong();
                long second = node(call("POST",draft,"writer-a",v2,200)).asLong();
                call("GET",active,"reader-a",null,404);
                call("GET",path+"/versions/"+first+"?env=uat-a","reader-a",null,403);
                call("GET",draft,"reader-a",null,403);
                call("GET",draft.replace("uat-a","uat-b"),"writer-a",null,403);
                call("GET",draft+"&limit=101","writer-a",null,400);
                call("GET",draft+"&before=0","writer-a",null,400);
                var newest = node(call("GET",draft+"&limit=1","writer-a",null,200));
                require(newest.size()==1 && newest.get(0).path("version").asLong()==second
                        && newest.get(0).path("author").asText().equals("writer-a")
                        && newest.get(0).hasNonNull("createdAt") && !newest.get(0).has("markdown"),
                        "version history metadata or pagination incorrect");
                var older = node(call("GET",draft+"&before="+second,"writer-a",null,200));
                require(older.size()==1 && older.get(0).path("version").asLong()==first,
                        "version cursor omitted or duplicated a draft");
                call("PUT",change+"&expected=0&version="+first,"writer-a",null,200);
                require(node(call("GET",active,"reader-a",null,200)).path("markdown").asText()
                        .equals("first edition"),"wrong active draft");
                call("PUT",change+"&expected=0&version="+second,"writer-a",null,409);
                call("PUT",change+"&expected=1&version="+second,"writer-a",null,200);
                require(node(call("GET",active,"reader-a",null,200)).path("markdown").asText()
                        .equals("second edition"),"old active edition remained visible");
                call("GET",active.replace("uat-a","uat-b"),"reader-a",null,403);
                call("DELETE",change+"&expected=2","writer-a",null,200);
                call("GET",active,"reader-a",null,404);
                call("PUT",change+"&expected=3&version="+first,"writer-a",null,200);
                require(node(call("GET",active,"reader-a",null,200)).path("version").asLong()==first,
                        "rollback failed");
                require(db.queryForObject("SELECT count(*) FROM knowledge_manual_audit WHERE environment='uat-a'",
                        Long.class)==4,"manual transitions not audited");
            });
            runCase("KB-02", () -> {
                String path="/api/manuals/index-runbook";
                String draft=path+"/versions?env=uat-a", publish=path+"/active?env=uat-a";
                String search="/api/manuals/search?env=uat-a&query=";
                long old=node(call("POST",draft,"writer-a",Map.of("title","Old","markdown","oldmarker"),200)).asLong();
                long newer=node(call("POST",draft,"writer-a",Map.of("title","New","markdown","newmarker"),200)).asLong();
                long broken=node(call("POST",draft,"writer-a",Map.of("title","Broken","markdown","indexfailurefixture"),200)).asLong();
                require(node(call("GET",search+"oldmarker","reader-a",null,200)).isEmpty(),"draft matched");
                call("PUT",publish+"&expected=0&version="+old,"writer-a",null,200);
                require(node(call("GET",search+"oldmarker","reader-a",null,200)).get(0).path("version").asLong()==old,
                        "published manual did not match");
                call("PUT",publish+"&expected=1&version="+broken,"writer-a",null,422);
                require(node(call("GET",search+"oldmarker","reader-a",null,200)).size()==1,"failed index replaced active");
                call("PUT",publish+"&expected=1&version="+newer,"writer-a",null,200);
                require(node(call("GET",search+"oldmarker","reader-a",null,200)).isEmpty(),"old version matched");
                require(node(call("GET",search+"newmarker","reader-a",null,200)).size()==1,"new version did not match");
                call("GET",search.replace("uat-a","uat-b")+"newmarker","reader-a",null,403);
                require(node(call("GET",search.replace("uat-a","uat-b")+"newmarker","reader-ab",null,200)).isEmpty(),
                        "cross-environment match");
                call("DELETE",publish+"&expected=2","writer-a",null,200);
                require(node(call("GET",search+"newmarker","reader-a",null,200)).isEmpty(),"withdrawn version matched");
                call("PUT",publish+"&expected=3&version="+old,"writer-a",null,200);
                context.close();
                start(true,true);
                require(node(call("GET",search+"oldmarker","reader-a",null,200)).size()==1,"rollback index unavailable");
            });
            runCase("KB-03", () -> {
                String manual="/api/manuals/chat-manual", env="?env=uat-a";
                long version=node(call("POST",manual+"/versions"+env,"writer-a",
                        Map.of("title","ManualFixture","markdown","manualchatkeyword"),200)).asLong();
                call("PUT",manual+"/active"+env+"&expected=0&version="+version,"writer-a",null,200);
                for (String path : List.of("/api/chat","/api/chat_stream")) {
                    String query="查手册 环境=uat-a manualchatkeyword";
                    var answer=call("POST",path,"reader-a",Map.of("question",query),200).body();
                    require(answer.contains("ManualFixture") && answer.contains("manualchatkeyword") &&
                            answer.contains("版本 "+version),"manual source missing");
                    if (path.endsWith("_stream")) {
                        var types=new ArrayList<String>();
                        for (String line:answer.split("\\R")) if(line.startsWith("data:"))
                            types.add(json.readTree(line.substring(5)).path("type").asText());
                        require(types.equals(List.of("session","content","done")),"wrong manual SSE sequence");
                    }
                    require(call("POST",path,"reader-a",Map.of("question",query.replace("uat-a","uat-b")),200)
                            .body().contains("权限"),"private manual query accepted");
                }
                call("DELETE",manual+"/active"+env+"&expected=1","writer-a",null,200);
                require(call("POST","/api/chat","reader-a",Map.of("question","查手册 环境=uat-a manualchatkeyword"),200)
                        .body().contains("没有匹配内容"),"withdrawn manual returned in chat");
                verifyNoInteractions(context.getBean(ChatService.class),context.getBean(AiOpsService.class),
                        context.getBean("standardChatModel"),context.getBean("aiOpsChatModel"));
            });
            runCase("KB-04", () -> {
                var catalog=context.getBean(ManualCatalog.class);
                var lookup=new org.example.alert.AlertManualLookup(new org.example.alert.AlertManualLookup.Settings(
                        List.of(new org.example.alert.AlertManualLookup.Binding("fixture","fixture-node","uat-a"))),
                        catalog,json);
                String path="/api/manuals/alert-manual", env="?env=uat-a";
                long first=node(call("POST",path+"/versions"+env,"writer-a",
                        Map.of("title","Old","markdown","alertpoolmarker oldhint"),200)).asLong();
                long second=node(call("POST",path+"/versions"+env,"writer-a",
                        Map.of("title","New","markdown","alertpoolmarker newhint"),200)).asLong();
                var labels=json.readTree("""
                        {"job":"fixture","instance":"fixture-node"}
                        """);
                call("PUT",path+"/active"+env+"&expected=0&version="+first,"writer-a",null,200);
                require(lookup.find(labels,"alertpoolmarker","").references().contains("@"+first+"#"),
                        "initial version not referenced");
                call("PUT",path+"/active"+env+"&expected=1&version="+second,"writer-a",null,200);
                var latest=lookup.find(labels,"alertpoolmarker","");
                require(latest.references().contains("@"+second+"#") && latest.prompt().contains("newhint") &&
                        !latest.prompt().contains("oldhint"),"superseded manual leaked");
                require(lookup.find(json.readTree("""
                        {"job":"fixture","instance":"fixture-node","environment":"uat-b"}
                        """),"alertpoolmarker","").status().equals("environment-mismatch"),"label widened scope");
                call("DELETE",path+"/active"+env+"&expected=2","writer-a",null,200);
                require(lookup.find(labels,"alertpoolmarker","").status().equals("no-match"),"withdrawn manual leaked");
            });
            runCase("KB-05", this::manualVectorLifecycle);
            if (System.getenv("ARGUS_UAT_OLLAMA_DIGEST")!=null)
                runCase("KB-06", this::manualRealEmbedding);
            runCase("CODE-01", () -> {
                long rev = revision("replica-a");
                String put = "/api/assets/replica-a/error-dictionary?env=uat-a&revision=";
                String get = "/api/assets/replica-a/error-codes/40400?env=uat-a";
                var original = Map.of("repository","fixture-repo","commit","a".repeat(40),"path","src/ErrorCode.java",
                        "entries",List.of(Map.of("code",40400,"symbol","NOT_FOUND","message","missing","httpStatus",404,"line",12)));
                var update = Map.of("repository","fixture-repo","commit","b".repeat(40),"path","src/ErrorCode.java",
                        "entries",List.of(Map.of("code",40400,"symbol","NOT_FOUND","message","gone","httpStatus",410,"line",13)));
                call("GET",get,"reader-a",null,404);
                call("PUT",put+rev,"reader-a",original,403);
                call("PUT",put+rev,"writer-a",original,204);
                call("PUT",put+rev,"writer-a",original,204);
                call("PUT",put+rev,"writer-a",update,409);
                call("GET",get.replace("uat-a","uat-b"),"reader-a",null,403);
                call("GET",get.replace("replica-a","other-a"),"reader-a",null,404);
                var definition = node(call("GET",get,"reader-a",null,200));
                require(definition.path("commit").asText().equals("a".repeat(40)) &&
                        definition.path("definition").path("line").asInt()==12,"missing source provenance");
                var historical = Instant.now();
                long next = save("uat-a","writer-a",a,rev);
                call("PUT",put+rev,"writer-a",update,409);
                call("GET",get,"reader-a",null,404);
                call("PUT",put+next,"writer-a",update,204);
                require(node(call("GET",get,"reader-a",null,200)).path("definition").path("httpStatus").asInt()==410,
                        "wrong current definition");
                require(node(call("GET",get+"&at="+historical,"reader-a",null,200)).equals(definition),
                        "historical definition changed");
            });
            String exportedDictionary = System.getenv("ARGUS_UAT_ERROR_DICTIONARY");
            if (exportedDictionary != null) runCase("CODE-02", () -> {
                var source = json.readTree(Files.readString(Path.of(exportedDictionary)));
                call("PUT","/api/assets/replica-b/error-dictionary?env=uat-a&revision="+revision("replica-b"),
                        "writer-a",source,204);
                var found = node(call("GET","/api/assets/replica-b/error-codes/40400?env=uat-a","reader-a",null,200));
                require(found.path("commit").equals(source.path("commit")) &&
                        found.path("path").equals(source.path("path")) &&
                        found.path("definition").path("symbol").asText().equals("NOT_FOUND") &&
                        found.path("definition").path("message").asText().equals("资源不存在"),"wrong source definition");
            });
            runCase("CODE-03", () -> {
                var request = new org.springframework.mock.web.MockHttpServletRequest();
                var requestAttributes = new org.springframework.web.context.request.ServletRequestAttributes(request);
                org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(requestAttributes);
                ErrorCodeTool scoped;
                try {
                    var api = context.getBean(AssetApi.class);
                    org.junit.jupiter.api.Assertions.assertThrows(org.springframework.web.server.ResponseStatusException.class,
                            api::errorCodeTool);
                    request.addHeader("X-Asset-User", "reader-a");
                    request.addHeader("X-Asset-Token", tokens.get("reader-a"));
                    scoped = api.errorCodeTool();
                } finally {
                    org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
                    requestAttributes.requestCompleted();
                }
                var callback = org.springframework.ai.support.ToolCallbacks.from(scoped)[0];
                require(callback.getToolDefinition().name().equals("lookupErrorCode"), "wrong tool name");
                var found = json.readTree(callback.call("""
                        {"service":"秒杀系统","code":40400,"deployment":"replica-a"}
                        """));
                require(found.path("status").asText().equals("FOUND") &&
                        found.path("definition").path("commit").asText().equals("b".repeat(40)),
                        "tool failed to resolve alias and return provenance");
                require(scoped.lookup("seckill",40400,null,null,null).status().equals("AMBIGUOUS_DEPLOYMENT"),
                        "tool selected one replica without a target");
                require(scoped.lookup("仅隐藏环境",40400,"uat-b",null,null).status().equals("FORBIDDEN"),
                        "tool queried an unauthorized environment");
                require(scoped.lookup("仅隐藏环境",40400,null,null,null).status().equals("UNKNOWN"),
                        "tool leaked hidden service");
                require(scoped.lookup("other",40400,null,"replica-a",null).status().equals("NO_DEPLOYMENT"),
                        "tool allowed cross-service deployment selection");
                require(scoped.lookup("other",40400,null,"other-a",null).status().equals("CODE_OR_DICTIONARY_NOT_FOUND"),
                        "tool should stop when the dictionary is missing");
                require(scoped.lookup("seckill",40400,null,"replica-a","invalid").status().equals("INVALID_INPUT"),
                        "tool accepted invalid historical time");
            });
            runCase("CODE-04", () -> {
                var query = "秒杀系统的 40400 是什么意思？ 环境=uat-a 部署=replica-a";
                var answer = node(call("POST","/api/chat","reader-a",Map.of("question",query),200))
                        .path("data").path("answer").asText();
                require(answer.contains("NOT_FOUND") && answer.contains("HTTP 410") &&
                        answer.contains("b".repeat(40)) && answer.contains("src/ErrorCode.java:13"),
                        "chat missing code provenance");
                var stream = call("POST","/api/chat_stream","reader-a",Map.of("question",query),200).body();
                List<String> types = new ArrayList<>();
                for (String line : stream.split("\\R")) if (line.startsWith("data:"))
                    types.add(json.readTree(line.substring(5)).path("type").asText());
                require(types.equals(List.of("session","content","done")) && stream.contains(answer),
                        "SSE sequence or answer differed");
                for (String path : List.of("/api/chat", "/api/chat_stream")) {
                    for (String bare : List.of("40400 是什么？", "错误码 40400 什么意思？"))
                        require(call("POST",path,"reader-a",Map.of("question",bare),200)
                                .body().contains("请提供错误码对应的服务名称"),"missing scope guessed");
                    require(call("POST",path,"reader-a",Map.of("question","秒杀系统的 40400 是什么意思？"),200)
                            .body().contains("请指定部署"),"ambiguity guessed");
                    require(call("POST",path,"reader-a",Map.of("question","秒杀系统的 40400 是什么意思？ 环境=uat-b"),200)
                            .body().contains("权限"),"unauthorized chat query");
                    require(call("POST",path,"reader-a",Map.of("question","other 的 40400 是什么意思？"),200)
                            .body().contains("未登记"),"missing dictionary guessed");
                }
                verifyNoInteractions(context.getBean(ChatService.class),context.getBean(AiOpsService.class),
                        context.getBean("standardChatModel"),context.getBean("aiOpsChatModel"));
            });
            runCase("CODE-05", () -> {
                save("uat-a","writer-a",asset("svc-sync-fixture","SERVICE"),0);
                var target = asset("sync-fixture","DEPLOYMENT");
                target.put("host","host-test");
                target.put("service","svc-sync-fixture");
                long rev = save("uat-a","writer-a",target,0);
                var baseSync = "/api/assets/sync-fixture/error-sync?env=uat-a";
                var lookup = "/api/assets/sync-fixture/error-codes/40400?env=uat-a";
                var dictionary = Map.of("repository","fixture-repo","commit","c".repeat(40),"path","src/ErrorCode.java",
                        "entries",List.of(Map.of("code",40400,"symbol","NOT_FOUND","message","candidate","httpStatus",404,"line",12)));
                var submission = Map.of("revision",rev,"artifactSha256","a".repeat(64),"dictionary",dictionary);
                call("POST",baseSync,"reader-a",submission,403);
                call("POST",baseSync,"writer-a",Map.of("revision",rev,"artifactSha256","bad","dictionary",dictionary),400);
                String id = node(call("POST",baseSync,"writer-a",submission,202)).asText();
                require(node(call("POST",baseSync,"writer-a",submission,202)).asText().equals(id),"retry duplicated candidate");
                call("GET",lookup,"reader-a",null,404);
                call("GET",baseSync,"reader-a",null,403);
                var review = "/api/assets/error-sync/"+id+"/review?env=";
                call("POST",review+"uat-b&approve=true","initializer",null,404);
                call("POST",review+"uat-a&approve=true","reader-a",null,403);
                call("POST",review+"uat-a&approve=true","writer-a",null,204);
                call("POST",review+"uat-a&approve=true","writer-a",null,204);
                call("POST",review+"uat-a&approve=false","writer-a",null,409);
                require(node(call("GET",lookup,"reader-a",null,200)).path("commit").asText().equals("c".repeat(40)),
                        "approval did not publish");
                var audit = node(call("GET",baseSync,"writer-a",null,200)).get(0);
                require(audit.path("reviewer").asText().equals("writer-a") && audit.path("decision").asText().equals("APPROVED")
                        && audit.path("artifactSha256").asText().equals("a".repeat(64)), "missing sync review audit");
                String stale = node(call("POST",baseSync,"writer-a",Map.of("revision",rev,"artifactSha256","b".repeat(64),
                        "dictionary",dictionary),202)).asText();
                save("uat-a","writer-a",target,rev);
                var staleReview = "/api/assets/error-sync/"+stale+"/review?env=uat-a";
                call("POST",staleReview+"&approve=true","writer-a",null,409);
                call("POST",staleReview+"&approve=false","writer-a",null,204);
                call("GET",lookup,"reader-a",null,404);
            });
            runCase("CODE-06", () -> {
                var current = node(call("GET","/api/assets?env=uat-a","writer-a",null,200));
                var oldRevision = node(call("GET","/api/assets/history/sync-fixture?env=uat-a",
                        "writer-a",null,200)).get(1);
                long revision = oldRevision.path("revision").asLong();
                var at = Instant.ofEpochSecond(oldRevision.path("changedAt").decimalValue().longValue(),
                        oldRevision.path("changedAt").decimalValue().remainder(java.math.BigDecimal.ONE)
                                .movePointRight(9).longValue()).plusNanos(1000);
                String lookup = "/api/assets/sync-fixture/error-codes/40400?env=uat-a&at="+at;
                String revoke = "/api/assets/sync-fixture/error-dictionary/revoke?env=uat-a&revision="+revision;
                var reason = Map.of("reason","incorrect provenance");
                call("GET",lookup,"reader-a",null,200);
                call("POST",revoke,"reader-a",reason,403);
                call("POST",revoke.replace("uat-a","uat-b"),"initializer",reason,404);
                var audit = node(call("POST",revoke,"writer-a",reason,200));
                require(audit.path("actor").asText().equals("writer-a") && audit.path("reason").asText()
                        .equals("incorrect provenance"),"revocation audit missing");
                require(node(call("POST",revoke,"writer-a",Map.of("reason","retry"),200)).equals(audit),"retry changed audit");
                call("GET",lookup,"reader-a",null,404);
                require(node(call("GET","/api/assets?env=uat-a","writer-a",null,200)).equals(current),
                        "revocation changed deployment data");
            });
            var onlyB=asset("only-b","SERVICE");save("uat-b","initializer",onlyB,0);
            runCase("SEC-01",()->{callWith("GET",resolve("seckill","uat-a"),"reader-a",null,401,false,null);var req=HttpRequest.newBuilder(URI.create(base+resolve("seckill","uat-a"))).header("X-API-Key","wrong").GET().build();require(http.send(req,HttpResponse.BodyHandlers.ofString()).statusCode()==401,"wrong API key");});
            runCase("SEC-02",()->{
                int before=requests.size();
                for(String[] pair:new String[][]{{null,null},{"reader-a","MISSING"},{"reader-a","wrong"},{"forged","wrong"}}){try{callWith("GET",resolve("seckill",null),pair[0],null,403,true,pair[1]);}catch(AssertionError e){}}
                require(requests.subList(before,requests.size()).stream().allMatch(r->r.get("status").equals(403)),"missing identity or invalid token returned HTTP 500, expected 403");
            });
            runCase("SEC-03",()->{long n=count();int i=requests.size();for(boolean write:List.of(true,false)){try{call(write?"PUT":"GET",write?"/api/assets?env=uat-a&expected=0":resolve("seckill","uat-b"),write?"reader-a":"writer-a",write?asset("forbidden","HOST"):null,403);}catch(AssertionError e){}}require(count()==n,"unauthorized write changed data");require(requests.subList(i,requests.size()).stream().allMatch(r->r.get("status").equals(403)),"HTTP status contract violated");});
            runCase("SEC-04",()->{var r=resolved("秒杀系统",null,"reader-a");require(r.path("status").asText().equals("OK")&&r.path("candidates").size()==1&&r.path("deployments").size()==2,"hidden candidate affects visible result");});
            runCase("SEC-05",()->{for(String suffix:List.of("","&at="+Instant.now())){var r=node(call("GET",resolve("仅隐藏环境",null)+suffix,"reader-a",null,200));require(r.path("status").asText().equals("UNKNOWN")&&r.path("candidates").isEmpty()&&r.path("deployments").isEmpty(),"hidden data leakage");}});
            runCase("SEC-06",()->{var r=resolved("秒杀系统",null,"reader-ab");require(r.path("status").asText().equals("AMBIGUOUS")&&r.path("deployments").isEmpty(),"ambiguity");require(resolved("秒杀系统","uat-a","reader-ab").path("deployments").size()==2,"explicit environment");});
            runCase("SEC-07",()->{
                long n=count();int first=requests.size();
                List<Map<String,Object>> bad=new ArrayList<>();var id=asset("invalid/id","HOST");bad.add(id);var kind=asset("bad-kind","UNKNOWN");bad.add(kind);var label=new LinkedHashMap<>(a);label.put("id","bad-label");label.put("prometheus",Map.of("job",".*","instance","x"));bad.add(label);
                for(var obj:bad)try{call("PUT","/api/assets?env=uat-a&expected=0","writer-a",obj,400);}catch(AssertionError e){}
                for(String path:List.of(resolve("  ","uat-a"),resolve("seckill","uat-a")+"&at=invalid"))try{call("GET",path,"reader-a",null,400);}catch(AssertionError e){}
                try{call("PUT","/api/assets?env=uat-a&expected=0","writer-a",null,400);}catch(AssertionError e){}
                require(count()==n,"invalid input wrote data");require(requests.subList(first,requests.size()).stream().allMatch(r->r.get("status").equals(400)),"invalid input returned HTTP 500, expected 400");
            });
            runCase("SEC-08",()->{long n=count();int i=requests.size();for(String method:List.of("GET","PUT"))try{callWith(method,method.equals("GET")?resolve("seckill",null):"/api/assets?env=uat-a&expected=0","initializer",method.equals("PUT")?asset("forged","HOST"):null,403,true,tokens.get("reader-a"));}catch(AssertionError e){}require(count()==n,"forged actor wrote data");require(requests.subList(i,requests.size()).stream().allMatch(r->r.get("status").equals(403)),"forged identity returned HTTP 500");});
            runCase("SEC-09",()->{var obj=asset("audit-host","HOST");obj.put("actor","initializer");long rev=save("uat-a","writer-a",obj,0);require("writer-a".equals(db.queryForObject("select actor from asset_revision where revision=?",String.class,rev)),"actor spoofed");});
            runCase("AST-01",()->require(resolved("seckill","uat-a","reader-a").equals(resolved("秒杀系统","uat-a","reader-a")),"name alias mismatch"));
            runCase("AST-02",()->{var r=resolved("other","uat-a","reader-a");require(r.path("deployments").size()==1&&r.path("deployments").get(0).path("deployment").path("id").asText().equals("other-a"),"service crossed");});
            runCase("AST-03",()->{var r=resolved("seckill","uat-a","reader-a");Set<String> ids=new HashSet<>();r.path("deployments").forEach(d->ids.add(d.path("deployment").path("id").asText()));require(ids.equals(Set.of("replica-a","replica-b")),"replicas differ");});
            runCase("AST-04",()->{var r=resolved("seckill","uat-a","reader-a");for(var d:r.path("deployments"))if(d.path("deployment").path("id").asText().equals("replica-b"))require(d.path("missing").size()==2&&d.path("deployment").path("loki").isNull()&&d.path("deployment").path("prometheus").isNull(),"missing labels fabricated");});
            runCase("AST-05",()->{var r=resolved("unknown","uat-a","reader-a");require(r.path("status").asText().equals("UNKNOWN")&&r.path("deployments").isEmpty(),"unknown mismatch");});
            runCase("DB-03",()->{var obj=asset("lifecycle","HOST");long first=save("uat-a","writer-a",obj,0);obj.put("name","changed");save("uat-a","writer-a",obj,first);toggle(obj,false);toggle(obj,true);require(db.queryForObject("select count(*) from asset_revision where id='lifecycle'",Integer.class)==4,"history lost");require(db.queryForObject("select count(*) from (select actor,previous,lag(body) over(order by revision) old from asset_revision where id='lifecycle') x where actor <> 'writer-a' or previous is distinct from old",Integer.class)==0,"previous or actor mismatch");});
            runCase("DB-04",()->{var obj=asset("race","HOST");long rev=save("uat-a","writer-a",obj,0);var pool=Executors.newFixedThreadPool(2);CountDownLatch gate=new CountDownLatch(1);int begin=requests.size();List<Future<?>> futures=new ArrayList<>();for(String name:List.of("r1","r2"))futures.add(pool.submit(()->{try{gate.await();var update=new LinkedHashMap<>(obj);update.put("name",name);call("PUT","/api/assets?env=uat-a&expected="+rev,"writer-a",update,200);}catch(Throwable e){}}));gate.countDown();for(var f:futures)f.get();pool.shutdown();List<Integer> statuses=requests.subList(begin,requests.size()).stream().map(r->(Integer)r.get("status")).sorted().toList();require(db.queryForObject("select count(*) from asset_revision where id='race'",Integer.class)==2,"lost or duplicated write");require(statuses.equals(List.of(200,409)),"concurrent HTTP statuses "+statuses+", expected [200, 409]");});
            runCase("DB-05",()->{long n=count();int first=requests.size();for(String[] ref:new String[][]{{"missing","svc-seckill"},{"host-test","missing"},{"svc-other","svc-seckill"},{"host-test","host-test"},{"host-test","only-b"}}){var obj=asset("bad-ref","DEPLOYMENT");obj.put("host",ref[0]);obj.put("service",ref[1]);try{call("PUT","/api/assets?env=uat-a&expected=0","writer-a",obj,400);}catch(AssertionError e){}}require(count()==n,"invalid reference wrote data");require(requests.subList(first,requests.size()).stream().allMatch(r->r.get("status").equals(400)),"bad references returned HTTP 500");});
            runCase("AST-06",()->{toggle(a,false);require(resolved("seckill","uat-a","reader-a").path("deployments").size()==1,"inactive deployment visible");toggle(a,true);require(resolved("seckill","uat-a","reader-a").path("deployments").size()==2,"restore duplicate");});
            runCase("AST-07",()->{for(var obj:List.of(host,svc)){toggle(obj,false);require(resolved("seckill","uat-a","reader-a").path("deployments").isEmpty(),"inactive parent visible");require(!node(call("GET","/api/assets?env=uat-a","reader-a",null,200)).path((String)obj.get("id")).path("asset").path("active").asBoolean(),"inactive missing from list");toggle(obj,true);require(resolved("seckill","uat-a","reader-a").path("deployments").size()==2,"restore duplicates");}});
            runCase("AST-08",()->{long on=revision("replica-a");String before=db.queryForObject("select changed_at::text from asset_revision where revision=?",String.class,on);toggle(a,false);long off=revision("replica-a");String offAt=db.queryForObject("select changed_at::text from asset_revision where revision=?",String.class,off);require(!before.equals(offAt),"database timestamps share a tick, boundary unproven");String t=db.queryForObject("select to_char(changed_at at time zone 'UTC','YYYY-MM-DD\"T\"HH24:MI:SS.US\"Z\"') from asset_revision where revision=?",String.class,on);require(node(call("GET",resolve("seckill","uat-a")+"&at="+t,"reader-a",null,200)).path("deployments").size()==2,"historical deployment missing");String offT=db.queryForObject("select to_char(changed_at at time zone 'UTC','YYYY-MM-DD\"T\"HH24:MI:SS.US\"Z\"') from asset_revision where revision=?",String.class,off);require(node(call("GET",resolve("seckill","uat-a")+"&at="+offT,"reader-a",null,200)).path("deployments").size()==1,"off boundary wrong");toggle(a,true);});
            runCase("AST-09",()->{var obj=asset("ambiguous","SERVICE");obj.put("aliases",List.of("秒杀系统"));save("uat-a","writer-a",obj,0);var r=resolved("秒杀系统","uat-a","reader-a");require(r.path("status").asText().equals("AMBIGUOUS")&&r.path("deployments").isEmpty(),"first candidate chosen");toggle(obj,false);});
            runCase("AST-10",()->{long old=revision("replica-a");String t=db.queryForObject("select to_char(changed_at at time zone 'UTC','YYYY-MM-DD\"T\"HH24:MI:SS.US\"Z\"') from asset_revision where revision=?",String.class,old);host.put("name","虚构新主机名");save("uat-a","writer-a",host,revision("host-test"));a.put("prometheus",Map.of("job","seckill","instance","uat-instance-new"));save("uat-a","writer-a",a,old);String now=resolved("seckill","uat-a","reader-a").toString();String past=call("GET",resolve("seckill","uat-a")+"&at="+t,"reader-a",null,200).body();require(now.contains("uat-instance-new")&&now.contains("虚构新主机名")&&past.contains("uat-instance-a")&&!past.contains("虚构新主机名"),"historical label or host mismatch");});
            runCase("AST-11",()->{for(int i=0;i<20;i++){host.put("name","latest-"+i);long rev=save("uat-a","writer-a",host,revision("host-test"));require(node(call("GET","/api/assets?env=uat-a","reader-a",null,200)).path("host-test").path("revision").asLong()==rev,"latest revision invisible");}});
            runCase("AST-12",()->{toggle(a,false);toggle(b,false);require(resolved("seckill","uat-a","reader-a").path("status").asText().equals("NO_DEPLOYMENT"),"no deployment mislabeled");toggle(a,true);toggle(b,true);});
            runCase("IMP-01",()->{
                long n=count();
                var host=asset("import-host","HOST");
                var svc=asset("import-service","SERVICE");
                var dep=asset("import-deploy","DEPLOYMENT");
                dep.put("host","import-host");dep.put("service","import-service");
                var snapshot=Map.of("source","manifest:test","assets",List.of(dep,svc,host));
                String p="/api/assets/imports/preview?env=uat-a";
                call("POST",p,"reader-a",snapshot,403);
                var changes=node(call("POST",p,"writer-a",snapshot,200)).path("changes");
                require(changes.size()==3&&changes.get(0).path("status").asText().equals("CREATE")&&count()==n,"bad preview");
                List<JsonNode> drafts=new ArrayList<>();changes.forEach(c->drafts.add(c.path("draft")));
                var ids=node(call("POST","/api/assets/candidates/batch?env=uat-a","writer-a",drafts,200));
                require(ids.size()==3&&count()==n,"submission applied changes");
                call("POST","/api/assets/candidates/review-batch?env=uat-b&approve=true","initializer",ids,404);
                call("POST","/api/assets/candidates/review-batch?env=uat-a&approve=true","writer-a",ids,200);
                require(count()==n+3&&resolved("import-service","uat-a","reader-a").path("deployments").size()==1,"batch did not apply references");
                var repeated=node(call("POST",p,"writer-a",snapshot,200)).path("changes");
                require(repeated.get(0).path("status").asText().equals("UNCHANGED"),"repeat preview differs");
            });
            runCase("IMP-02",()->{
                var good=Map.of("source","manifest:test","expected",0,"asset",asset("rollback-host","HOST"));
                var dep=asset("rollback-deploy","DEPLOYMENT");
                dep.put("host","rollback-host");dep.put("service","missing-service");
                var bad=Map.of("source","manifest:test","expected",0,"asset",dep);
                var ids=node(call("POST","/api/assets/candidates/batch?env=uat-a","writer-a",List.of(good,bad),200));
                long n=count();
                call("POST","/api/assets/candidates/review-batch?env=uat-a&approve=true","writer-a",ids,400);
                require(count()==n,"failed batch partially wrote asset revisions");
                call("POST","/api/assets/candidates/review-batch?env=uat-a&approve=false","writer-a",ids,200);
            });
            runCase("IMP-03",()->{
                String p="/api/assets/imports/preview?env=uat-a";
                var target=Map.of("labels",Map.of("job","seckill","instance","fresh-01"),"health","up","scrapeUrl","http://do-not-fetch.invalid");
                var map=List.of(Map.of("deployment","replica-a","job","seckill","instance","fresh-01"));
                var data=Map.of("source","prometheus:test","prometheus",Map.of("status","success","data",Map.of("activeTargets",List.of(target))),"targets",map);
                var preview=node(call("POST",p,"writer-a",data,200));
                require(preview.path("changes").get(0).path("draft").path("asset").path("prometheus").path("instance").asText().equals("fresh-01"),"binding mismatch");
                require(!preview.toString().contains("do-not-fetch"),"target URL copied");
                var dup=Map.of("source","prometheus:test","prometheus",Map.of("status","success","data",Map.of("activeTargets",List.of(target,target))),"targets",map);
                var conflict=node(call("POST",p,"writer-a",dup,200));
                require(conflict.path("changes").isEmpty()&&conflict.path("warnings").get(0).asText().contains("DUPLICATE_TARGET"),"duplicate target accepted");
            });
            runCase("IMP-04",()->{
                var host=asset("restore-host","HOST");long first=save("uat-a","writer-a",host,0);
                host.put("name","modified");long second=save("uat-a","writer-a",host,first);
                String hist="/api/assets/history/restore-host";
                call("GET",hist+"?env=uat-a","reader-a",null,403);
                var history=node(call("GET",hist+"?env=uat-a","writer-a",null,200));
                require(history.size()==2&&history.get(0).path("revision").asLong()==second&&history.get(0).path("previous").path("name").asText().equals("restore-host"),"audit history mismatch");
                var id=node(call("POST",hist+"/restore-candidate?env=uat-a&revision="+first,"writer-a",null,200)).asText();
                require(revision("restore-host")==second,"restore applied before approval");
                call("POST","/api/assets/candidates/"+id+"/review?env=uat-a&approve=true","writer-a",null,200);
                require(revision("restore-host")>second,"restore did not append revision");
            });
            runCase("CHAT-01",()->{String answer=node(call("POST","/api/chat","reader-a",Map.of("question","秒杀系统部署在哪？","id","uat-assets-001"),200)).path("data").path("answer").asText();require(answer.contains("uat-a")&&answer.contains("seckill")&&answer.contains("replica-a")&&answer.contains("replica-b")&&answer.contains("latest-19")&&answer.contains("uat-instance-new")&&answer.contains("service_name=seckill-app"),"chat mapping mismatch");});
            runCase("CHAT-02",()->{String s=call("POST","/api/chat_stream","reader-a",Map.of("question","秒杀系统部署在哪？","id","uat-sse"),200).body();List<String> types=new ArrayList<>();for(String line:s.split("\\R"))if(line.startsWith("data:"))types.add(json.readTree(line.substring(5)).path("type").asText());require(types.equals(List.of("session","content","done")),"SSE sequence "+types);require(s.contains("replica-a")&&s.contains("replica-b"),"SSE differs");});
            runCase("CHAT-03",()->{String missing=node(callWith("POST","/api/chat","reader-a",Map.of("question","秒杀系统部署在哪？"),200,true,"MISSING")).path("data").path("answer").asText();require(missing.contains("权限"),"missing token answer");require(call("POST","/api/chat","reader-a",Map.of("question","未知服务部署在哪？"),200).body().contains("未找到"),"unknown guessed");require(call("POST","/api/chat","reader-ab",Map.of("question","秒杀系统部署在哪？"),200).body().contains("指定环境"),"ambiguous guessed");});
            runCase("CHAT-04",()->{for(String suffix:List.of("部署在哪","部署在哪里","部署在哪儿"))for(String mark:List.of("","?","？")){String s=call("POST","/api/chat","reader-a",Map.of("question","  秒杀系统  "+suffix+mark+"  "),200).body();require(s.contains("replica-a"),"suffix not routed");}});
            runCase("CHAT-05",()->{for(var t:traces)require(t.get("model_calls").equals(0)&&t.get("aiops_service_calls").equals(0)&&t.get("chat_service_calls").equals(0),"unexpected model or investigation entry");verifyNoInteractions(context.getBean(ChatService.class),context.getBean(AiOpsService.class),context.getBean("standardChatModel"),context.getBean("aiOpsChatModel"));});
            runCase("TRACE-01",()->{
                var log=(ch.qos.logback.classic.Logger)org.slf4j.LoggerFactory.getLogger(org.example.common.RequestEvidence.class);
                var lines=new java.util.concurrent.CopyOnWriteArrayList<String>();
                var appender=new ch.qos.logback.core.AppenderBase<ch.qos.logback.classic.spi.ILoggingEvent>(){
                    @Override protected void append(ch.qos.logback.classic.spi.ILoggingEvent e){lines.add(e.getFormattedMessage());}
                };
                appender.start();log.addAppender(appender);
                try {
                    for(String path:List.of("/api/chat","/api/chat_stream")){
                        var response=call("POST",path,"reader-a",Map.of("question","秒杀系统部署在哪？"),200);
                        String id=response.headers().firstValue("X-Trace-Id").orElseThrow();
                        require(id.equals(requests.get(requests.size()-1).get("request_id")),"trace header changed");
                        String line=null;
                        for(int i=0;i<100&&line==null;i++){
                            line=lines.stream().filter(l->l.contains("trace_id="+id+" ")).findFirst().orElse(null);
                            if(line==null)Thread.sleep(10);
                        }
                        require(line!=null&&line.contains("route=ASSET http_status=200 outcome=COMPLETE")
                                &&line.contains("async_worker="+path.endsWith("_stream"))
                                &&line.endsWith("model=0 planner=0 executor=0 prometheus=0 loki=0"),"missing terminal evidence: "+line);
                    }
                    require(lines.size()==2,"duplicate terminal evidence");
                } finally {log.detachAppender(appender);appender.stop();}
            });
            runCase("CHAT-06",()->{var store=context.getBean(SessionStore.class);require(store.getMessages("uat-assets-001").isEmpty()&&store.getMessages("uat-sse").isEmpty(),"asset answer persisted");var service=context.getBean(ChatService.class);when(service.buildSystemPrompt(anyList())).thenReturn("uat");when(service.executeChat(any(),anyString())).thenReturn("ordinary reply");call("POST","/api/chat","reader-a",Map.of("question","普通追问","id","uat-assets-001"),200);verify(service).buildSystemPrompt(argThat(List::isEmpty));require(store.getMessages("uat-assets-001").size()==2,"follow-up not stored");});
            runCase("DB-07",()->{
                var admin=new JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource(System.getenv("ARGUS_UAT_JDBC").replace("/argus_uat","/postgres"),"argustest",""));
                var pool=context.getBean(com.zaxxer.hikari.HikariDataSource.class);pool.setConnectionTimeout(1500);
                admin.execute("ALTER DATABASE argus_uat ALLOW_CONNECTIONS false");
                admin.queryForList("SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname='argus_uat'");
                pool.getHikariPoolMXBean().softEvictConnections();
                clearInvocations(context.getBean(ChatService.class),context.getBean(AiOpsService.class),context.getBean("standardChatModel"),context.getBean("aiOpsChatModel"));
                try{require(call("POST","/api/chat","reader-a",Map.of("question","秒杀系统部署在哪？"),200).body().contains("暂不可用"),"database failure guessed");verifyNoInteractions(context.getBean(ChatService.class),context.getBean(AiOpsService.class),context.getBean("standardChatModel"),context.getBean("aiOpsChatModel"));}
                finally{admin.execute("ALTER DATABASE argus_uat ALLOW_CONNECTIONS true");}
                boolean recovered=false;long recoveryStart=System.nanoTime();
                for(int i=0;i<15;i++){
                    try{recovered=resolved("seckill","uat-a","reader-a").path("status").asText().equals("OK");}catch(AssertionError e){}
                    if(recovered)break;Thread.sleep(1000);
                }
                require(recovered,"database recovery failed within bounded retry window");
                Files.writeString(evidence.resolve("database-recovery.json"),json.writeValueAsString(Map.of("recovered",true,"elapsed_ms",(System.nanoTime()-recoveryStart)/1000000)));
            });
            context.close();start(true,false);
            runCase("SEC-10",()->call("GET",resolve("seckill",null),"reader-a",null,403));
            context.close();start(false,false);
            runCase("CHAT-07",()->require(call("POST","/api/chat","reader-a",Map.of("question","秒杀系统部署在哪？"),200).body().contains("未启用"),"disabled routes to investigation"));
        }finally{
            embedding.stop(0);
            if(context!=null)context.close();
            Files.writeString(evidence.resolve("http-cases.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(cases));
            Files.write(evidence.resolve("requests.jsonl"),requests.stream().map(r->{try{return json.writeValueAsString(r);}catch(Exception e){throw new RuntimeException(e);}}).toList());
            Files.writeString(evidence.resolve("trace.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(traces));
        }
        long failed=cases.stream().filter(c->c.get("result").equals("FAIL")).count();
        require(failed==0,"Acceptance cases failed="+failed+", see http-cases.json");
    }

    private void manualVectorLifecycle() throws Exception {
        var basePath="/api/manuals/vectors";
        var env="?env=vector-uat";
        var operator="vector-writer";
        var query="/api/manuals/search"+env+"&query=semanticfixture";
        int before=embedded.size();
        call("GET",query+"&mode=vector","reader-a",null,403);
        call("GET","/api/manuals/search?env=uat-a&query=semanticfixture&mode=vector","reader-a",null,503);
        call("GET",query+"&mode=unknown",operator,null,400);
        require(embedded.size()==before,"invalid or unauthorized query left Argus");
        require(node(call("GET",query+"&mode=vector",operator,null,200)).isEmpty(),"empty environment returned hits");
        require(embedded.size()==before,"empty search called provider");

        long first=node(call("POST",basePath+"/versions"+env,operator,
                Map.of("title","First","markdown","poolmarker firstconcept"),200)).asLong();
        long bad=node(call("POST",basePath+"/versions"+env,operator,
                Map.of("title","Invalid vector","markdown","badembeddingfixture"),200)).asLong();
        long next=node(call("POST",basePath+"/versions"+env,operator,
                Map.of("title","Second","markdown","secondconcept"),200)).asLong();
        require(embedded.size()==before,"draft indexed before publication");
        var change=basePath+"/active"+env+"&expected=";
        call("PUT",change+"0&version="+first,operator,null,200);
        require(node(call("GET",query,operator,null,200)).isEmpty(),"semantic fixture unexpectedly keyword matched");
        for (var mode:List.of("vector","hybrid"))
            require(node(call("GET",query+"&mode="+mode,operator,null,200)).get(0).path("version").asLong()==first,
                    mode+" failed to retrieve semantically equivalent fixture");
        var bm25AndVector=node(call("GET","/api/manuals/search"+env+"&query=poolmarker&mode=hybrid",operator,null,200));
        require(bm25AndVector.size()==1 && bm25AndVector.get(0).path("score").asDouble() > 0.03,"RRF did not fuse duplicate hit");
        require(node(call("GET","/api/manuals/search"+env+"&query=unrelatedfixture&mode=vector",operator,null,200)).isEmpty(),
                "unrelated vector passed similarity threshold");

        call("PUT",change+"1&version="+bad,operator,null,503);
        require(node(call("GET",query+"&mode=vector",operator,null,200)).get(0).path("version").asLong()==first,
                "failed embedding changed the searchable version");
        require(db.queryForObject("select count(*) from knowledge_manual_chunk where version=?",Long.class,bad)==0,
                "failed build left partial chunks");
        call("PUT",change+"1&version="+next,operator,null,200);
        require(node(call("GET",query+"&mode=hybrid",operator,null,200)).isEmpty(),"superseded version still matched");
        require(db.queryForObject("select count(*) from knowledge_manual_vector where version=?",Long.class,first)==0,
                "superseded vectors were not removed");
        require(db.queryForObject("select count(*) from knowledge_manual_chunk where version=?",Long.class,first)==0,
                "superseded chunks were not removed");
        var secondQuery="/api/manuals/search"+env+"&query=secondconcept";
        require(node(call("GET",secondQuery+"&mode=vector",operator,null,200)).get(0).path("version").asLong()==next,
                "new version not searchable");

        context.close(); start(true,true);
        require(node(call("GET",secondQuery+"&mode=hybrid",operator,null,200)).get(0).path("version").asLong()==next,
                "vectors not available after restart");
        vectorRevision="fixture-v2";
        context.close(); start(true,true);
        int after=embedded.size();
        call("GET",secondQuery+"&mode=hybrid",operator,null,409);
        require(embedded.size()==after,"outdated index sent query to provider");
        require(node(call("GET",secondQuery,operator,null,200)).get(0).path("version").asLong()==next,
                "embedding revision change disabled BM25");
        call("PUT",change+"2&version="+next,operator,null,200);
        call("DELETE",change+"2",operator,null,200);
        for (var mode:List.of("bm25","vector","hybrid"))
            require(node(call("GET",secondQuery+"&mode="+mode,operator,null,200)).isEmpty(),mode+" recalled withdrawn version");
        require(db.queryForObject("select count(*) from knowledge_manual_vector where version=?",Long.class,next)==0,
                "withdrawn vectors were not removed");
        call("PUT",change+"3&version="+first,operator,null,200);
        require(node(call("GET",query+"&mode=hybrid",operator,null,200)).get(0).path("version").asLong()==first,
                "rollback failed to rebuild vectors");
    }

    private void manualRealEmbedding() throws Exception {
        var digest=System.getenv("ARGUS_UAT_OLLAMA_DIGEST");
        var tags=json.readTree(http.send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:11434/api/tags")).timeout(Duration.ofSeconds(5)).build(),
                HttpResponse.BodyHandlers.ofString()).body()).path("models");
        require(java.util.stream.StreamSupport.stream(tags.spliterator(),false).anyMatch(row ->
                "all-minilm:22m".equals(row.path("name").asText()) && digest.equals(row.path("digest").asText())),
                "local embedding fixture digest mismatch");
        context.close(); realEmbedding=true;
        try {
            start(true,true);
            String[] ids={"connections","certificate","disk"};
            String[] documents={
                    "Database connection pool exhausted. JDBC threads cannot borrow a database connection. "
                            +"Inspect Hikari active and pending connections and look for leaked database handles.",
                    "The application TLS certificate has expired. Renew the HTTPS certificate and reload the proxy.",
                    "Disk partition is full. Inspect filesystem usage, rotate old application logs and reclaim storage."
            };
            String[] queries={"No database handles available to the application",
                              "Browsers reject HTTPS because the security credential is out of date",
                              "Storage has run out of free space on the server"};
            var expected=new LinkedHashMap<String,Long>();
            var owner="real-vector-writer";
            for (int i=0;i<ids.length;i++) expected.put(ids[i],publishManual("real-vector",owner,ids[i],documents[i],0));
            long decoy=publishManual("vector-shadow","vector-shadow-writer","hidden",queries[0],0);
            String primary="/api/manuals/search?env=real-vector&query=";
            var rankings=new ArrayList<Map<String,Object>>();
            var correct=new LinkedHashMap<String,Integer>();
            for (String mode:List.of("bm25","vector","hybrid")) {
                int topOne=0;
                for (int i=0;i<queries.length;i++) {
                    var path=primary+URLEncoder.encode(queries[i],java.nio.charset.StandardCharsets.UTF_8)+"&mode="+mode;
                    var hits=node(call("GET",path,owner,null,200));
                    var found=new ArrayList<String>();
                    for (var hit:hits) {
                        String id=hit.path("id").asText();
                        require(expected.containsKey(id) && expected.get(id)==hit.path("version").asLong(),
                                "cross-environment or wrong-version citation");
                        found.add(id);
                    }
                    if (!found.isEmpty() && ids[i].equals(found.get(0))) topOne++;
                    rankings.add(Map.of("mode",mode,"query",queries[i],"expected",ids[i],"rankedIds",found));
                }
                correct.put(mode,topOne);
            }
            call("GET","/api/manuals/search?env=vector-shadow&query=database&mode=vector",owner,null,403);
            require(db.queryForObject("SELECT count(*) FROM knowledge_manual_vector WHERE version=?",Long.class,decoy)>0,
                    "cross-environment control did not index");
            var target=primary+URLEncoder.encode(queries[0],java.nio.charset.StandardCharsets.UTF_8);
            var original=node(call("GET",target+"&mode=vector",owner,null,200));
            require(original.size()>0 && "connections".equals(original.get(0).path("id").asText()),
                    "semantic positive control did not rank first");
            long old=expected.get("connections");
            long replacement=publishManual("real-vector",owner,"connections",
                    "JDBC database connection pool exhaustion. Investigate unavailable database handles and pending borrowers.",1);
            for (var mode:List.of("bm25","vector","hybrid")) {
                var hits=node(call("GET",target+"&mode="+mode,owner,null,200));
                for (var hit:hits) require(hit.path("version").asLong()!=old,"old version recalled by "+mode);
                require(!hits.isEmpty() && hits.get(0).path("version").asLong()==replacement,
                        "replacement version not first for "+mode);
            }
            call("DELETE","/api/manuals/connections/active?env=real-vector&expected=2",owner,null,200);
            for (var mode:List.of("bm25","vector","hybrid")) for (var hit:node(call("GET",target+"&mode="+mode,owner,null,200)))
                require(!hit.path("id").asText().equals("connections"),"withdrawn manual recalled by "+mode);
            require(correct.get("vector")>=2 && correct.get("hybrid")>=2,"semantic ranking positive controls insufficient");
            Files.writeString(evidence.resolve("manual-ollama-ranking.json"),json.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(Map.of("model","all-minilm:22m","digest",digest,"dimension",384,"top1",correct,
                            "queries",rankings,"expiredCitationCount",0,"wrongEnvironmentCitationCount",0)));
        } finally {
            if(context!=null) context.close();
            realEmbedding=false;
            start(true,true);
        }
    }

    private long publishManual(String env,String user,String id,String markdown,long expected) throws Exception {
        var path="/api/manuals/"+id;
        long version=node(call("POST",path+"/versions?env="+env,user,
                Map.of("title",id,"markdown",markdown),200)).asLong();
        call("PUT",path+"/active?env="+env+"&expected="+expected+"&version="+version,user,null,200);
        return version;
    }
}
