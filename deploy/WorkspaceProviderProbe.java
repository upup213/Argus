package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.example.asset.WorkspacePolicy;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;

/** Opt-in paid smoke test. Pass a loopback Ollama /api/chat URL via SSH forwarding. */
public class WorkspaceProviderProbe {
    static class Policy extends WorkspacePolicy {
        Revision<AlertReportRouter.Choice> state=new Revision<>(0,new AlertReportRouter.Choice("",""));
        Policy() { super(null,null); }
        @Override public <T> Revision<T> current(String category,String subject,Class<T> type,T fallback) {
            return new Revision<>(state.revision(),type.cast(state.value()));
        }
        @Override public void save(String category,String subject,String actor,long revision,Object value) {
            if (revision!=state.revision()) throw new AssertionError("stale policy");
            state=new Revision<>(revision+1,(AlertReportRouter.Choice)value);
        }
    }
    public static void main(String[] args) throws Exception {
        var meters=new SimpleMeterRegistry();
        var router=new AlertReportRouter(new ObjectMapper(),meters,
                "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions","qwen-plus",
                System.getenv("DASHSCOPE_API_KEY"),"https://api.deepseek.com/chat/completions",
                "deepseek-flash",System.getenv("DEEPSEEK_API_KEY"),args[0],"qwen2.5:0.5b",90);
        var policy=new Policy();
        var field=AlertReportRouter.class.getDeclaredField("policy");
        field.setAccessible(true);
        field.set(router,policy);
        var successes=new ArrayList<String>();
        var db=new JdbcTemplate() {
            @Override public int update(String sql,Object... values) {
                if ("provider".equals(values[3]) && "success".equals(values[4]))
                    successes.add((String)values[6]);
                return 1;
            }
        };
        try(var trace=new AgentTrace(db,UUID.randomUUID(),1)) {
            for(String name:List.of("primary","backup")) {
                router.configure("probe",new WorkspacePolicy.Revision<>(policy.state.revision(),
                        new AlertReportRouter.Choice(name,"ollama")));
                var session=router.new Investigation(System.nanoTime(),trace);
                if(!"ACTIVE".equals(session.call("Reply with just the word ACTIVE.").strip()))
                    throw new AssertionError(name);
            }
            if (!router.report("Synthetic test","UP OK",trace).isValid()) throw new AssertionError();
            if (!successes.equals(List.of("primary","backup","ollama"))) throw new AssertionError(successes);
            System.out.println("PASS "+successes);
        } finally { meters.close(); }
    }
}
