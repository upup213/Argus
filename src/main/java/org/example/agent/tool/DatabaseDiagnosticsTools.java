package org.example.agent.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.time.*;
import java.util.*;

@Component
@ConfigurationProperties(prefix="argus.diagnostics")
public class DatabaseDiagnosticsTools {
    public record Target(String host, int port, String schema, String username, String password) {
        @Override public String toString() { return "Target[redacted]"; }
    }
    private Map<String,String> instances = Map.of();
    private Map<String,Target> databases = Map.of();
    public void setInstances(Map<String,String> instances) { this.instances = Map.copyOf(instances); }
    public void setDatabases(Map<String,Target> databases) { this.databases = Map.copyOf(databases); }

    public record Finding(String kind, String object, long thread, long count, long millis) {}
    public record Result(String status, String database, String capturedAt, List<Finding> rows) {}

    // A granted metadata lock on the same object is a candidate, not proof of incompatibility.
    private static final String LOCKS = """
        SELECT /*+ MAX_EXECUTION_TIME(800) */ 'MDL', w.object_name, COALESCE(h.owner_thread_id,0),
               COUNT(DISTINCT w.owner_thread_id), 0
        FROM performance_schema.metadata_locks w
        LEFT JOIN performance_schema.metadata_locks h ON h.object_schema=w.object_schema
          AND h.object_name=w.object_name AND h.object_type=w.object_type
          AND h.lock_status='GRANTED' AND h.owner_thread_id<>w.owner_thread_id
        WHERE w.object_schema=? AND w.object_type='TABLE' AND w.lock_status='PENDING'
        GROUP BY w.object_name,h.owner_thread_id
        UNION ALL
        SELECT 'INNODB',d.object_name,b.blocking_thread_id,COUNT(DISTINCT b.requesting_thread_id),0
        FROM performance_schema.data_lock_waits b JOIN performance_schema.data_locks d
          ON d.engine=b.engine AND d.engine_lock_id=b.requesting_engine_lock_id
        WHERE d.object_schema=?
        GROUP BY d.object_name,b.blocking_thread_id ORDER BY 4 DESC LIMIT 5
        """;
    private static final String TRANSACTIONS = """
        SELECT /*+ MAX_EXECUTION_TIME(800) */ 'TX','',e.thread_id,1,FLOOR(e.timer_wait/1000000000)
        FROM performance_schema.events_transactions_current e
        JOIN performance_schema.threads t USING(thread_id)
        WHERE t.processlist_db=? AND e.state='ACTIVE' AND e.timer_wait>=5000000000000
        ORDER BY e.timer_wait DESC LIMIT 5
        """;
    private static final String SLOW = """
        SELECT /*+ MAX_EXECUTION_TIME(800) */ 'SLOW','',thread_id,1,FLOOR(TIME_TO_SEC(query_time)*1000)
        FROM mysql.slow_log WHERE db=? AND start_time>=FROM_UNIXTIME(?) AND start_time<FROM_UNIXTIME(?)
        ORDER BY query_time DESC LIMIT 5
        """;

    @Tool(description="查询白名单实例的 MySQL 表元数据锁候选持有线程和 InnoDB 阻塞线程，最多五组")
    public Result queryDatabaseLockWaits(String instance) { return query(instance, LOCKS,null,null); }

    @Tool(description="查询当前默认库为目标库且已运行至少五秒的事务，最多五条")
    public Result queryLongTransactions(String instance) { return query(instance,TRANSACTIONS,null,null); }

    @Tool(description="按 UTC 起止时间查询 MySQL 表慢日志，最长一小时，只返回线程和耗时")
    public Result querySlowQueries(String instance,String start,String end) {
        try {
            var a=Instant.parse(start);
            var b=Instant.parse(end);
            if (a.isBefore(b) && Duration.between(a,b).compareTo(Duration.ofHours(1))<=0)
                return query(instance,SLOW,a,b);
        } catch (DateTimeException | NullPointerException ignored) {}
        return new Result("INVALID_SCOPE","",Instant.now().toString(),List.of());
    }

    public boolean configured(String instance) {
        return instance!=null && instances.containsKey(instance) && databases.containsKey(instances.get(instance));
    }

    private Result query(String instance,String sql,Instant start,Instant end) {
        String at=Instant.now().toString();
        if (!configured(instance)) return new Result("INVALID_SCOPE","",at,List.of());
        String id=instances.get(instance);
        Target t=databases.get(id);
        if (!id.matches("[a-zA-Z0-9_-]{1,64}") || t.host()==null || !t.host().matches("[a-zA-Z0-9.-]+")
                || t.port()<1 || t.port()>65535 || t.schema()==null || !t.schema().matches("[a-zA-Z0-9_-]+")
                || t.username()==null || t.username().isBlank() || t.password()==null || t.password().isBlank())
            return new Result("INVALID_CONFIG","",at,List.of());
        String url="jdbc:mysql://"+t.host()+":"+t.port()+"/?sslMode=REQUIRED&connectTimeout=1200&socketTimeout=1800";
        try (var c=DriverManager.getConnection(url,t.username(),t.password())) {
            c.setReadOnly(true);
            if (start!=null) {
                try (var stmt=c.createStatement();
                     var rs=stmt.executeQuery("SELECT @@global.slow_query_log AND FIND_IN_SET('TABLE',@@global.log_output)>0")) {
                    if (!rs.next() || !rs.getBoolean(1)) return new Result("DISABLED",id,at,List.of());
                }
            }
            try (var stmt=c.prepareStatement(sql)) {
                stmt.setString(1,t.schema());
                if (sql.equals(LOCKS)) stmt.setString(2,t.schema());
                if (start!=null) {
                    stmt.setBigDecimal(2,java.math.BigDecimal.valueOf(start.toEpochMilli(),3));
                    stmt.setBigDecimal(3,java.math.BigDecimal.valueOf(end.toEpochMilli(),3));
                }
                var rows=new ArrayList<Finding>();
                try (var rs=stmt.executeQuery()) {
                    while (rs.next()) {
                        String object=rs.getString(2);
                        rows.add(new Finding(rs.getString(1),object!=null && object.matches("[a-zA-Z0-9_]{0,64}")?object:"redacted",
                                rs.getLong(3),rs.getLong(4),rs.getLong(5)));
                    }
                }
                return new Result(rows.isEmpty()?"EMPTY":"OK",id,at,List.copyOf(rows));
            }
        } catch (SQLException ex) {
            return new Result(ex.getErrorCode()==1142 || ex.getErrorCode()==1143?"DENIED":"UNAVAILABLE",id,at,List.of());
        }
    }
}
