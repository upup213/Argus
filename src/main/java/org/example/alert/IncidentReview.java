package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.DatabaseDiagnosticsTools.Finding;
import org.example.agent.tool.DatabaseDiagnosticsTools.Result;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

// Render from the event's own observations only. Never forward model text or raw logs.
final class IncidentReview {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private static final ResourceBundle MESSAGES = ResourceBundle.getBundle("alert-messages", Locale.ROOT);
    static String message(String name, String field, String fallback) {
        String key = name+"."+field;
        return MESSAGES.containsKey(key) ? MESSAGES.getString(key) : fallback;
    }

    static String tip(String name) {
        return message(name,"tip","检查服务健康状态与采集链路");
    }

    static String render(AlertEventRepository.AlertEventView event, List<AgentTrace.Step> steps,
                         String state, ObjectMapper mapper) {
        boolean resolved = "resolved".equals(event.status());
        String status = resolved ? "告警已恢复" : "告警中";
        String time = TIME.format(event.startsAt());
        if (resolved && event.endsAt()!=null && !event.endsAt().isBefore(event.startsAt())) {
            long seconds = Duration.between(event.startsAt(),event.endsAt()).toSeconds();
            status += " · 持续 "+(seconds>=60 ? seconds/60+" 分 " : "")+seconds%60+" 秒";
            String end = TIME.format(event.endsAt());
            time += " 至 "+(end.substring(0,5).equals(time.substring(0,5)) ? end.substring(6) : end);
        }
        int attempt = Math.max(event.analysisAttempts(),steps.stream().mapToInt(AgentTrace.Step::attempt).max().orElse(0));
        List<AgentTrace.Step> current = steps.stream().filter(x -> x.attempt()==attempt).toList();
        List<String> lines = new ArrayList<>();
        lines.add(status+(state.isBlank()?"":" · "+state));
        if ("pool".equals(message(event.alertName(),"view",""))) {
            pool(lines, current, steps, mapper);
        } else {
            lines.add(0,message(event.alertName(),"title","告警复盘"));
            var facts = IncidentEvidence.chain(current,mapper);
            lines.add(facts.isEmpty()?"暂无可用证据，根因待核实":"\n关键观测");
            facts.stream().limit(5).forEach(f -> lines.add("• "+f.text()));
            lines.add("\n建议先"+tip(event.alertName()));
        }
        var references = current.stream().map(IncidentEvidence::reference).filter(s -> !s.isEmpty()).distinct().toList();
        if (!references.isEmpty()) {
            lines.add("\n检索参考（不计入现场证据）");
            references.forEach(ref -> lines.add("• "+ref));
        }
        lines.add("\n北京时间 "+time);
        return String.join("\n",lines);
    }

    private static void pool(List<String> lines, List<AgentTrace.Step> current,
                             List<AgentTrace.Step> steps, ObjectMapper mapper) {
        Map<String,Long> values = new HashMap<>();
        boolean timeout = false;
        for (var step : current) {
            String safe = IncidentEvidence.summary(step);
            if ("HIKARI_TIMEOUT".equals(safe)) timeout = true;
            if (!safe.startsWith("OK metric=")) continue;
            String[] parts = safe.substring(10).split(" ");
            if (parts.length!=5 || parts[1].equals("samples=0")) continue;
            String key = parts[0].equals("PENDING") ? "max=" : "last=";
            for (String field : parts) if (field.startsWith(key)) {
                try {
                    double v = Double.parseDouble(field.substring(key.length()));
                    if (v>=0 && v<=Integer.MAX_VALUE && v==Math.rint(v)) values.put(parts[0],(long)v);
                } catch (NumberFormatException ignored) { /* Missing evidence stays unknown. */ }
            }
        }
        Long active=values.get("ACTIVE"), capacity=values.get("MAX_POOL"), pending=values.get("PENDING");
        boolean full = active!=null && active>0 && active.equals(capacity);
        lines.add(0,full?"数据库连接池在观测窗口末尾满载":timeout?"获取数据库连接超时":"数据库连接池出现排队");
        Finding lock = lock(steps,mapper);
        if (lock!=null && full) {
            lines.add("\n可能原因");
            lines.add("数据库锁等待可能延长了连接占用时间，导致连接池排队"+(timeout?"，部分请求获取连接超时。":"。"));
        } else if (lock==null) lines.add("\n排队原因待核实，现有证据无法确认锁竞争。");
        lines.add("\n关键证据");
        if (active!=null && capacity!=null && capacity>0)
            lines.add("• 活跃连接 / 容量（窗口末值） "+active+"/"+capacity);
        if (pending!=null) lines.add("• 等待连接峰值 "+pending);
        if (timeout) lines.add("• 应用日志记录了获取连接超时");
        if (lock!=null) lines.add("• "+lock.object()+" 有 "+lock.count()+" 个线程等待"
                +("MDL".equals(lock.kind())?"元数据锁":"InnoDB 锁"));
        if (lines.get(lines.size()-1).equals("\n关键证据")) lines.set(lines.size()-1,"暂无可用的连接池指标或日志");
        for (var step : current) {
            String safe = IncidentEvidence.summary(step);
            if (safe.startsWith("日志样本检索 ")) lines.add("• "+safe);
            if (safe.matches("OK metric=HTTP_(5XX_RATIO|P99_SECONDS) .*"))
                lines.add("• 告警前 15 分钟 "+IncidentEvidence.readable(safe));
            if (!"executor".equals(step.stage())) continue;
            if (!"OK".equals(step.outcome())) {
                if (step.detail().contains(" metric=HTTP_5XX_RATIO ")) lines.add("• 业务错误率缺少有效样本");
                if (step.detail().contains(" metric=HTTP_P99_SECONDS ")) lines.add("• 业务延迟缺少有效样本");
            }
            if (step.detail().startsWith("queryLongTransactions liveRows=") || step.detail().startsWith("querySlowQueries liveRows="))
                lines.add("• "+(step.detail().startsWith("queryLong")?"长事务":"慢查询")+"复查"+switch(step.outcome()) {
                    case "OK" -> "有记录，关联性待核实";
                    case "EMPTY" -> "未命中";
                    case "DISABLED" -> "未启用";
                    default -> "未取得有效结果";
                });
            if (step.detail().startsWith("queryDatabaseLockWaits liveRows="))
                lines.add("• 锁等待复查"+switch(step.outcome()) {
                    case "OK" -> "仍有等待，是否同一阻塞源待核实";
                    case "EMPTY" -> "未命中，不能排除先前发生过阻塞";
                    default -> "未取得有效结果";
                });
        }
        lines.add("\n下一步");
        if (lock!=null) {
            String thread = lock.thread()>0 ? ("MDL".equals(lock.kind())?"候选持锁线程 ":"阻塞线程 ")+lock.thread() : "持锁线程";
            lines.add("先查告警时"+thread+" 的 SQL，再核对等待线程是否占用了应用连接。");
        } else lines.add("检查告警时的锁等待、慢 SQL 和长事务，核对连接归还情况。");
        lines.add("具体受影响的请求数仍待核实。");
    }

    private static Finding lock(List<AgentTrace.Step> steps, ObjectMapper mapper) {
        for (var step : steps) {
            if (!"db-locks".equals(step.stage()) || !"OK".equals(step.outcome())) continue;
            try {
                Result result = mapper.readValue(step.detail(),Result.class);
                if (!"OK".equals(result.status())) continue;
                for (Finding f : result.rows()) {
                    if (Set.of("MDL","INNODB").contains(f.kind()) && f.count()>0
                            && f.object().matches("[A-Za-z0-9_]{1,64}")) return f;
                }
            } catch (Exception ignored) { /* Older or incomplete snapshots cannot support a lock hypothesis. */ }
        }
        return null;
    }
}
