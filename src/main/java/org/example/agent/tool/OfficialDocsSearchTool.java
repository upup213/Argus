package org.example.agent.tool;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Explicit public documentation queries only. */
@Component
public final class OfficialDocsSearchTool {
    private record Page(String component, String version, String topics, String summary, URI uri) {
        boolean matches(String query) {
            return List.of(topics.split("\\|")).contains(query);
        }
    }

    private static Page pg(String version, String file, String topics, String summary) {
        return new Page("postgresql",version,topics,summary,
                URI.create("https://www.postgresql.org/docs/"+version+"/"+file+".html"));
    }

    private static final List<Page> PAGES = List.of(
            pg("16","explicit-locking","锁|锁等待|死锁|显式锁|deadlock|locking|pg_locks",
                    "显式锁与死锁。检查锁模式是否冲突，并核对事务取得锁的先后顺序。"),
            pg("16","monitoring-stats","监控|统计|活动会话|pg_stat_activity|wait_event",
                    "活动会话与统计信息。结合会话状态、等待类型和等待事件判断阻塞位置。"),
            pg("16","runtime-config-client","超时|锁超时|语句超时|lock_timeout|statement_timeout",
                    "超时设置。lock_timeout 限制等待锁的时间，statement_timeout 限制整条语句的时间。"),
            pg("17","explicit-locking","锁|锁等待|死锁|显式锁|deadlock|locking|pg_locks",
                    "显式锁与死锁。核对锁的冲突关系和事务获取锁的顺序。"),
            new Page("java","17","线程池|threadpoolexecutor|拒绝策略",
                    "ThreadPoolExecutor。结合核心线程数、最大线程数、队列容量和拒绝策略排查任务堆积。",
                    URI.create("https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/ThreadPoolExecutor.html")),
            new Page("java","17","httpclient|http客户端|连接超时",
                    "HttpClient。检查客户端连接超时与单次请求超时的配置。",
                    URI.create("https://docs.oracle.com/en/java/javase/17/docs/api/java.net.http/java/net/http/HttpClient.html"))
    );

    @FunctionalInterface
    interface Check { boolean reachable(URI uri) throws IOException, InterruptedException; }
    private final Check check;

    private final DashScopeDocs web;
    private final OfficialDocsSnapshots snapshots;

    @Autowired
    public OfficialDocsSearchTool(@Value("${argus.public-docs.online:false}") boolean online,
                                  @Value("${argus.public-docs.search:false}") boolean search,
                                  @Value("${spring.ai.dashscope.api-key:}") String key,
                                  @Value("${argus.public-docs.snapshot-dir:}") String snapshotDir) {
        this(search || !online ? null : onlineCheck(),search ? new DashScopeDocs(key,DashScopeDocs.http()) : null,
                search && !snapshotDir.isBlank() ? new OfficialDocsSnapshots(Path.of(snapshotDir)) : null);
    }

    public OfficialDocsSearchTool(boolean online, boolean search, String key) {
        this(search || !online ? null : onlineCheck(),search ? new DashScopeDocs(key,DashScopeDocs.http()) : null);
    }

    public OfficialDocsSearchTool(boolean online) { this(online ? onlineCheck() : null); }
    OfficialDocsSearchTool(Check check) { this(check,null); }
    OfficialDocsSearchTool(Check check, DashScopeDocs web) {
        this(check,web,null);
    }
    OfficialDocsSearchTool(Check check, DashScopeDocs web, OfficialDocsSnapshots snapshots) {
        this.check=check;
        this.web=web;
        this.snapshots=snapshots;
    }

    private static Check onlineCheck() {
        var http=HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(8)).build();
        return uri -> {
            var request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12))
                    .method("HEAD",HttpRequest.BodyPublishers.noBody()).build();
            var response=http.send(request,HttpResponse.BodyHandlers.discarding());
            return response.statusCode()==200 && response.headers().firstValue("Content-Type")
                    .orElse("").toLowerCase(Locale.ROOT).startsWith("text/html");
        };
    }

    public record Result(String status,String component,String version,String summary,URI url,Instant accessedAt,
                         String title,String bodySha256, OfficialDocsSnapshots.Comparison comparison) {
        Result(String status,String component,String version,String summary,URI url,Instant accessedAt,
               String title,String bodySha256) {
            this(status,component,version,summary,url,accessedAt,title,bodySha256,null);
        }
        Result compared(OfficialDocsSnapshots.Comparison value) {
            return new Result(status,component,version,summary,url,accessedAt,title,bodySha256,value);
        }
        Result(String status,String component,String version,String summary,URI url,Instant accessedAt) {
            this(status,component,version,summary,url,accessedAt,null,null);
        }
    }

    @Tool(name="searchOfficialDocs",description="按组件、固定版本和关键词检索官方资料，可选百炼联网搜索，返回的正文仅作引用。")
    public Result search(@ToolParam(description="postgresql 或 java") String component,
                         @ToolParam(description="明确的组件版本") String version,
                         @ToolParam(description="公开主题关键词") String topic) {
        if (component==null || version==null || topic==null || topic.length()>64)
            return new Result("INVALID_QUERY",null,null,null,null,null);
        var key=topic.strip().toLowerCase(Locale.ROOT);
        var page=page(component,version,key);
        String fallback=null;
        if (web!=null) {
            var query=DashScopeDocs.resolve(component,version,key);
            if (query==null) return new Result("NO_MATCH",null,null,null,null,null);
            try {
                var hit=web.search(query,page==null ? null : page.uri);
                if (hit!=null) return snapshots==null ? hit : hit.compared(snapshots.observe(query,hit));
                fallback="NO_VERIFIED_SOURCE";
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                fallback="UNAVAILABLE";
            } catch (IOException | IllegalArgumentException unavailable) {
                fallback="UNAVAILABLE";
            }
        }
        if (page!=null) {
            if (fallback!=null) return new Result(fallback,page.component,page.version,page.summary,page.uri,null);
            Instant accessed=null;
            if (check!=null) {
                try {
                    if (check.reachable(page.uri)) accessed=Instant.now();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } catch (IOException unavailable) {
                    // Retain the local reference without claiming a successful visit.
                }
            }
            return new Result(check==null ? "OFFLINE" : accessed==null ? "UNAVAILABLE" : "LINK_VERIFIED",
                    page.component,page.version,page.summary,page.uri,accessed);
        }
        return new Result(fallback==null ? "NO_MATCH" : fallback,null,null,null,null,null);
    }

    private static Page page(String component,String version,String key) {
        return PAGES.stream().filter(p -> p.component.equalsIgnoreCase(component)
                && p.version.equals(version) && p.matches(key)).findFirst().orElse(null);
    }

    public String answer(String command) {
        var parts=command.split("\\s+",4);
        if (parts.length!=4 || !"查官方文档".equals(parts[0]))
            return "请指定组件、版本和主题，例如「查官方文档 PostgreSQL 16 锁等待」。";
        var topics=parts[3].split("[、,，]",-1);
        if (topics.length==1) return format(search(parts[1],parts[2],topics[0]));
        if (topics.length>3 || parts[3].length()>194) return "每次最多查询三个公开主题。";
        var approved=new LinkedHashMap<Object,String>();
        for (String topic:topics) {
            String key=topic.strip().toLowerCase(Locale.ROOT);
            var query=DashScopeDocs.resolve(parts[1],parts[2],key);
            var local=page(parts[1],parts[2],key);
            if (query==null && (web!=null || local==null))
                return "有主题不在公开词表中，请检查组件版本和各个主题。";
            approved.putIfAbsent(web!=null || local==null ? query : local,key);
        }
        var answers=new java.util.ArrayList<String>();
        for (String topic:approved.values()) {
            if (Thread.currentThread().isInterrupted()) break;
            answers.add("主题 "+topic+"\n"+format(search(parts[1],parts[2],topic)));
        }
        if (answers.size()<approved.size()) answers.add("部分主题查询已中断。");
        return String.join("\n\n",answers);
    }

    private String format(Result result) {
        if ("WEB_VERIFIED".equals(result.status) || "CATALOGUE_VERIFIED".equals(result.status))
            return result.component+" "+result.version+("WEB_VERIFIED".equals(result.status)
                    ? " · 百炼联网搜索" : " · 固定官方链接回查")+" · 官方原文节选\n"
                    +plain(result.title)+"\n"+plain(result.summary)+"\n"+result.url+"\n官方正文访问时间 "+result.accessedAt+comparison(result.comparison);
        var state=switch (result.status) {
            case "NO_VERIFIED_SOURCE" -> "未找到符合指定版本和主题的官方正文。";
            case "UNAVAILABLE" -> web==null ? "未能在线核对官方链接。" : "联网搜索或官方正文暂不可用。";
            case "LINK_VERIFIED" -> "官方链接访问时间 "+result.accessedAt;
            case "OFFLINE" -> "离线模式，未联网核对链接。";
            default -> "未匹配公开主题，请指定 PostgreSQL 16、17 或 Java 17 和单个公开关键词。";
        };
        if (result.url==null) return state;
        return result.component+" "+result.version+" · 本地摘要\n"+result.summary+"\n"+result.url+"\n"+state;
    }

    private static String comparison(OfficialDocsSnapshots.Comparison comparison) {
        if (comparison==null) return "";
        String label=switch (comparison.status()) {
            case FIRST_SEEN -> "已建立正文基线";
            case UNCHANGED -> "正文与上次核验一致";
            case BODY_CHANGED -> "同一链接的正文较上次有变化";
            case SOURCE_CHANGED -> "本次来源链接变化，已建立新基线";
            case OUT_OF_ORDER -> "本次观测早于已保存的基线";
            case UNAVAILABLE -> "正文基线暂不可用";
        };
        return "\n"+label+(comparison.previousAt()==null ? "" : "，上次核验时间 "+comparison.previousAt());
    }

    private static String plain(String text) {
        return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                .replace("[","［").replace("]","］").replace("\u0060","｀");
    }
}
