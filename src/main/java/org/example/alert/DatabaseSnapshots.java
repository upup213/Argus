package org.example.alert;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.example.agent.tool.DatabaseDiagnosticsTools;
import org.example.agent.tool.DatabaseDiagnosticsTools.Result;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

@Component
@ConditionalOnProperty(name="alerting.enabled",havingValue="true")
final class DatabaseSnapshots {
    private final DatabaseDiagnosticsTools tools;
    private final AlertEventRepository repository;
    private final ObjectMapper mapper;
    private final Map<UUID,CompletableFuture<Void>> active = new ConcurrentHashMap<>();
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8),r -> new Thread(r,"database-snapshot"));

    DatabaseSnapshots(DatabaseDiagnosticsTools tools, AlertEventRepository repository, ObjectMapper mapper) {
        this.tools=tools;
        this.repository=repository;
        this.mapper=mapper;
    }

    @PreDestroy void stop() { pool.shutdownNow(); }

    void schedule(UUID id,AlertEvent alert) {
        String instance=alert.labels().get("instance");
        if (!"database".equals(alert.annotations().get("snapshot")) || !"firing".equals(alert.status())
                || !"seckill".equals(alert.labels().get("job")) || !tools.configured(instance)) return;
        var done=new CompletableFuture<Void>();
        active.put(id,done);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status==STATUS_COMMITTED) {
                    try {
                        pool.execute(() -> {
                            try (var trace=repository.trace(id,0)) {
                                capture(trace,"db-locks",()->tools.queryDatabaseLockWaits(instance));
                                capture(trace,"db-tx",()->tools.queryLongTransactions(instance));
                                Instant end=Instant.now();
                                capture(trace,"db-slow",()->tools.querySlowQueries(instance,end.minusSeconds(900).toString(),end.toString()));
                            } finally { finish(); }
                        });
                        return;
                    } catch (RejectedExecutionException busy) {
                        org.slf4j.LoggerFactory.getLogger(DatabaseSnapshots.class).warn("Snapshot queue full eventId={}",id);
                    }
                }
                finish();
            }
            private void finish() { done.complete(null); active.remove(id,done); }
        });
    }

    private void capture(AgentTrace trace,String stage,java.util.function.Supplier<Result> query) {
        long start=System.nanoTime();
        try {
            var result=query.get();
            trace.step(stage,result.status(),0,start,mapper.writeValueAsString(result));
        } catch (Exception ex) {
            trace.step(stage,"UNAVAILABLE",0,start,"");
        }
    }

    String evidence(UUID id) {
        var future=active.get(id);
        if (future!=null) {
            try { future.get(3,TimeUnit.SECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            catch (ExecutionException | TimeoutException ignored) {}
        }
        try { return describe(repository.steps(id),mapper); }
        catch (RuntimeException ex) { return "数据库快照读取失败"; }
    }

    static String describe(List<AgentTrace.Step> steps,ObjectMapper mapper) {
        var lines=new ArrayList<String>();
        for (var step:steps) {
            String name=switch(step.stage()) {
                case "db-locks" -> "锁等待";
                case "db-tx" -> "长事务";
                case "db-slow" -> "近 15 分钟慢查询";
                default -> "";
            };
            if (name.isEmpty()) continue;
            try {
                Result r=mapper.readValue(step.detail(),Result.class);
                if ("DISABLED".equals(r.status())) { lines.add("慢查询表日志未开启，历史耗时未知"); continue; }
                if ("EMPTY".equals(r.status())) { lines.add(name+"未命中"); continue; }
                if (!"OK".equals(r.status())) { lines.add(name+"采集失败"); continue; }
                var f=r.rows().get(0);
                if (!f.object().matches("[a-zA-Z0-9_]{0,64}")) continue;
                String time=Instant.parse(r.capturedAt()).atZone(java.time.ZoneId.of("Asia/Shanghai"))
                        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
                String info=switch(f.kind()) {
                    case "MDL" -> f.object()+" 有 "+f.count()+" 个线程等待元数据锁"
                            +(f.thread()>0?"，候选持锁线程 "+f.thread():"，未找到持锁线程");
                    case "INNODB" -> f.object()+" 有 "+f.count()+" 个线程等待 InnoDB 锁，阻塞线程 "+f.thread();
                    case "TX","SLOW" -> name+"最长 "+f.millis()+" 毫秒，线程 "+f.thread();
                    default -> "未识别";
                };
                lines.add(time+" "+info);
            } catch (Exception invalid) { lines.add(name+"快照不可用"); }
        }
        if (lines.stream().anyMatch(s -> s.contains("等待元数据锁") || s.contains("等待 InnoDB 锁")))
            lines.add("优先排查数据库锁竞争。长事务和慢查询需另行关联，不能仅凭时间认定阻塞来源。");
        return String.join("\n",lines);
    }
}
