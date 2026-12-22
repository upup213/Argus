# 连接池告警的 MySQL 证据

仅对首次写入、分析已启用的 seckill / SeckillPoolWaiting firing 事件执行。Webhook 事务提交后，两个后台线程按顺序查询锁等待、运行至少五秒的事务、近十五分钟表慢日志。等待队列最多八项。队列满时记录警告，采集任务没有跨进程重试。分析最多等待三秒，迟到证据可查事件轨迹，已生成的报告不会自动重写。

三个方法是本地 Spring AI @Tool。快照由服务按事件范围直接调用，Supervisor 使用已保存的结果。没有为模型开放 JDBC 地址、SQL 文本或任意选库能力。数据库阶段不占用原有六步工具额度。

## 配置示例

```yaml
argus:
  diagnostics:
    instances:
      seckill-01: mysql01
    databases:
      mysql01:
        host: ${MYSQL_MONITOR_HOST}
        port: 19179
        schema: seckill
        username: argus_ro
        password: ${MYSQL_MONITOR_PASSWORD}
```

可用多个实例名引用同一数据库。连接采用 TLS REQUIRED，不校验服务端身份。正式环境应配置可信 CA 与主机名校验。只允许可信内网来源。当前业务机通过 argus-db.socket 绑定内网，systemd 对来源做 IP 限制，转发至本机回环 MySQL。停用时先撤下实例映射，再停用 argus-db.socket 和 argus-db.service 并回收专用账号。不要改原业务账号权限。

## 授权范围

为转发端实际来源创建单独的 REQUIRE SSL 账号，限制并发连接。下方 USERNAME 代表完整账号与来源。最后一行仅适用于明确启用 TABLE 慢查询日志的环境。常驻实例未授予该行权限。

```sql
GRANT SELECT (OBJECT_SCHEMA,OBJECT_NAME,OWNER_THREAD_ID,LOCK_STATUS,OBJECT_TYPE) ON performance_schema.metadata_locks TO USERNAME;
GRANT SELECT (ENGINE,REQUESTING_ENGINE_LOCK_ID,REQUESTING_THREAD_ID,BLOCKING_THREAD_ID) ON performance_schema.data_lock_waits TO USERNAME;
GRANT SELECT (ENGINE,ENGINE_LOCK_ID,OBJECT_SCHEMA,OBJECT_NAME) ON performance_schema.data_locks TO USERNAME;
GRANT SELECT (THREAD_ID,STATE,TIMER_WAIT) ON performance_schema.events_transactions_current TO USERNAME;
GRANT SELECT (THREAD_ID,PROCESSLIST_DB) ON performance_schema.threads TO USERNAME;
GRANT SELECT (thread_id,query_time,start_time,db) ON mysql.slow_log TO USERNAME;
```

仅查询固定列，不取 SQL 原文。performance_schema 列权限跨库，工具按配置库过滤。长事务按线程当前默认库筛选，依赖事务采集已启用。慢查询只查表日志，按开始时间筛选，返回查询耗时与连接 ID，不能直接和 Performance Schema 线程 ID 关联。未开启时为 DISABLED，不等同于没有慢查询。

## 复核

按事件 UUID 查询 alert_trace_steps 的 db-locks、db-tx、db-slow 阶段。每项最多五行，飞书显示首行。MDL 仅列同表已授予的候选线程，不证明锁模式冲突。InnoDB 使用 data_lock_waits 提供的阻塞关系。快照反映各自查询时刻，各阶段并非同一事务快照。

2026-12-17 隔离演练 fa023bbf-d057-476e-8bb2-34b6221da74d。34 VU 共 658 次订单查询，628 次服务端错误。北京时间 17:19:54 触发告警，17:19:56 记录 seckill_order 的 30 个元数据锁等待线程，候选持锁线程 60。另有 43.42 秒长事务与慢查询，分别用于采集验证。活跃连接 30/30，等待 34，日志命中获取连接超时。17:19:59、17:20:04、17:20:39 分别发出告警、分析、恢复通知。现场证据在告警解除后仍可查询。演练后补充报告锁等待提示并复测构建，未重复注入故障。
