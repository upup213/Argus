package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.agent.tool.PrometheusMetrics;
import java.time.Instant;
import java.util.*;

final class IncidentEvidence {
    record Fact(long sequence, Instant recordedAt, int attempt, String stage, String text) {}

    static List<Fact> chain(List<AgentTrace.Step> steps, ObjectMapper mapper) {
        List<Fact> facts = new ArrayList<>();
        for (var step : steps) {
            String line = step.stage().startsWith("db-")
                    ? DatabaseSnapshots.describe(List.of(step), mapper)
                    : readable(summary(step));
            if (!line.isBlank()) facts.add(new Fact(step.sequence(), step.at(), step.attempt(), step.stage(), line));
        }
        return List.copyOf(facts);
    }

    static String valueText(String metric,double v) {
        if (metric.endsWith("_RATIO")) return String.format(Locale.ROOT,"%.1f%%",v*100);
        if (metric.endsWith("_SECONDS")) return String.format(Locale.ROOT,"%.2f 毫秒",v*1000);
        if (metric.equals("HEAP_BYTES")) return String.format(Locale.ROOT,"%.1f MiB",v/1048576);
        if (metric.equals("UP")) return v==1?"可达":"不可达";
        return String.format(Locale.ROOT,"%.2f",v)+(metric.endsWith("_RPS")?" 次/秒":"");
    }

    static String readable(String line) {
        if (line.startsWith("Prometheus 抓取状态")) return line;
        if (line.startsWith("日志样本检索 ")) return line;
        if (line.equals("HIKARI_TIMEOUT")) return "日志命中 SQLTransientConnectionException，获取数据库连接超时";
        if (line.startsWith("日志 EMPTY")) return "日志查询未命中，不能排除异常";
        if (line.startsWith("日志 OK")) return "日志查询返回 "+line.substring(line.lastIndexOf('=')+1)+" 条";
        if (line.startsWith("日志 ")) return "日志查询失败";
        if (line.isEmpty()) return "";
        if (!line.startsWith("OK metric=")) return line.startsWith("EMPTY")?"指标无数据":"未取得可用证据";
        String[] parts=line.substring(10).split(" ");
        String m=parts[0];
        String name=switch(m) {
            case "ORDER_RPS" -> "订单查询";
            case "HTTP_RPS" -> "全部 HTTP 请求";
            case "HTTP_5XX_RPS" -> "服务端错误";
            case "HTTP_5XX_RATIO" -> "业务错误率";
            case "HEALTH_REQUESTS_40S" -> "40 秒健康检查次数";
            case "HTTP_P99_SECONDS" -> "业务 P99";
            case "HEAP_BYTES","HEAP_RATIO" -> "堆占用";
            case "DISK_FREE_RATIO" -> "磁盘剩余";
            case "REDIS_SECONDS" -> "Redis 平均耗时";
            case "CPU_RATIO" -> "CPU 使用率";
            case "ACTIVE" -> "活跃连接";
            case "MAX_POOL" -> "连接池容量";
            case "PENDING" -> "连接等待数";
            case "UP" -> "采集端点";
            default -> "指标";
        };
        if (parts.length<3) return name+"已采集，缺少数值摘要";
        StringBuilder out=new StringBuilder(name);
        for (int i=2;i<parts.length;i++) {
            String[] pair=parts[i].split("=");
            try {
                double value=Double.parseDouble(pair[1]);
                if (Double.isFinite(value)) out.append(switch(pair[0]) {
                    case "min" -> " 最低 ";
                    case "max" -> " 最高 ";
                    default -> " 末值 ";
                }).append(valueText(m,value));
            } catch (NumberFormatException ignored) { return "指标数值无效"; }
        }
        return out.toString();
    }

    // Only export bounded lookup outcomes. Case details and runbook contents are not observations.
    static String reference(AgentTrace.Step step) {
        if (!"executor".equals(step.stage()) || "start".equals(step.outcome())) return "";
        String detail = step.detail();
        if (detail.startsWith("queryInternalDocs ") || detail.equals("queryInternalDocs")) {
            if ("OK".equals(step.outcome()) && detail.matches("queryInternalDocs ref=[A-Za-z0-9_-]{1,128}[.]md#[0-9]+"))
                return "内部文档已命中";
            return "EMPTY".equals(step.outcome()) ? "内部文档未命中" : "内部文档检索不可用";
        }
        if (detail.startsWith("recallIncidentReferences ") || detail.equals("recallIncidentReferences")) {
            if ("OK".equals(step.outcome()) && detail.matches("recallIncidentReferences cases=[1-3]"))
                return "历史案例命中 "+detail.charAt(detail.length()-1)+" 条，当前根因待验证";
            if ("EMPTY".equals(step.outcome()) && detail.equals("recallIncidentReferences cases=0"))
                return "历史案例未命中";
            return "历史案例查询不可用";
        }
        return "";
    }

    static String summary(AgentTrace.Step step) {
        if (!reference(step).isEmpty()) return "";
        if ("start".equals(step.outcome())) return "";
        if ("executor".equals(step.stage())) return safeStep(step.outcome(),step.detail());
        // Older investigation traces store the metric name as the stage. Only export counts.
        var counts=java.util.regex.Pattern.compile("^E[0-9]+ (OK|EMPTY) (n|rows)=([0-9]{1,6})(?: |$)")
                .matcher(step.detail());
        if (!counts.find() || !counts.group(1).equals(step.outcome())) return "";
        if ("rows".equals(counts.group(2)) && Set.of("LOGS","ERROR_LOGS").contains(step.stage()))
            return "日志 "+step.outcome()+" · rows="+counts.group(3);
        if ("n".equals(counts.group(2)) && Arrays.stream(PrometheusMetrics.Metric.values())
                .anyMatch(metric -> metric.name().equals(step.stage())))
            return step.outcome()+" metric="+step.stage()+" samples="+counts.group(3);
        return "";
    }

    static String safeStep(String outcome,String detail) {
        String state=Set.of("OK","EMPTY","TIMEOUT","INVALID_SCOPE","NO_FINITE_DATA","UNAVAILABLE").contains(outcome)
                ? outcome : "其他";
        var availability = java.util.regex.Pattern.compile(
                "^queryDeploymentAvailability successful=([0-9]{1,6}) samples=([1-9][0-9]{0,5})$").matcher(detail);
        if ("OK".equals(outcome) && availability.matches()) {
            int successful = Integer.parseInt(availability.group(1));
            int samples = Integer.parseInt(availability.group(2));
            if (successful <= samples)
                return "Prometheus 抓取状态：" + successful + "/" + samples + " 个样本抓取成功。";
        }
        if ("OK".equals(outcome) && detail.matches("inspectLogFile operation=(exceptions|timeouts|failures|context) [A-Za-z0-9,= ]{1,384}"))
            return "日志样本检索 "+detail.substring("inspectLogFile operation=".length());
        if ("OK".equals(outcome) && detail.matches("query(Logs|LogsByTraceId|ErrorLogs) rows=[1-9][0-9]{0,5}( truncated=true)? HIKARI_TIMEOUT"))
            return "HIKARI_TIMEOUT";
        if (detail.matches("query(Logs|LogsByTraceId|ErrorLogs) rows=[0-9]{1,6}( truncated=true)?"))
            return "日志 "+state+" · "+detail.substring(detail.indexOf(' ')+1);
        if (detail.matches("queryMetricRange metric=[A-Z_0-9]{1,48} samples=[0-9]{1,6}( (min|max|last)=[0-9.Ee+-]{1,32}){0,3}"))
            return state+" "+detail.substring(17);
        return "查询 "+state;
    }

}
