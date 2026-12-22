package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.InetSocketAddress;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Opt-in paid provider probe. Only synthetic event data is used. */
public class AlertCloudProbe {
    public static void main(String[] args) throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",e -> { e.sendResponseHeaders(401,-1); e.close(); });
        server.start();
        try {
            for (boolean primary:new boolean[]{true,false}) {
                String url=primary ? "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"
                        : "http://127.0.0.1:"+server.getAddress().getPort()+"/";
                var router=new AlertReportRouter(new ObjectMapper(),new SimpleMeterRegistry(),url,"qwen-plus",
                        primary ? System.getenv("DASHSCOPE_API_KEY") : "fixture",
                        primary ? "" : "https://api.deepseek.com/chat/completions","deepseek-flash",
                        System.getenv("DEEPSEEK_API_KEY"),"","",90);
                var db=new JdbcTemplate() {
                    @Override public int update(String query,Object... args) { return 1; }
                };
                try (var trace=new AgentTrace(db,UUID.randomUUID(),1)) {
                    var report=router.report("为合成演练事件 SampleLatency 生成简短中文报告。没有任何现场证据，根因未知。"
                            +"限100字，首行必须是 # 告警分析报告，依次使用 ## 活跃告警清单、## 告警根因分析、## 结论。不输出代码围栏。",
                            "",trace);
                    if (!report.isValid()) throw new AssertionError();
                    var session=router.new Investigation(System.nanoTime(),trace);
                    String decision=session.call("合成演练中，已完成 PENDING 查询。下一项仅允许 ACTIVE。仅输出 ACTIVE。");
                    if (!"ACTIVE".equals(decision.strip())) throw new AssertionError("invalid decision");
                    System.out.println((primary?"primary":"backup")+" PASS");
                }
            }
        } finally { server.stop(0); }
    }
}
