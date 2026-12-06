# 告警规则清单

> 数据性质：合成（脱敏模拟），非真实生产数据
> 适用范围：评测与演示
> 版本：v1　最后更新：2026-11-30

## 告警规则总表

| 告警名 | 所属服务 | 指标 | 阈值 | 持续时长 | 级别 | 处置手册 |
|---|---|---|---|---|---|---|
| HighCPUUsage | order-service | cpu_usage | 80% | 5m | P2 | cpu_high_usage.md |
| HighMemoryUsage | payment-service | mem_usage | 85% | 5m | P2 | memory_high_usage.md |
| HighDiskUsage | search-service | disk_usage | 80% | 10m | P2 | disk_high_usage.md |
| DiskInodeFull | report-service | inode_usage | 85% | 10m | P3 | disk_high_usage.md |
| ServiceUnavailable | gateway-service | http_5xx_rate | 5% | 1m | P1 | service_unavailable.md |
| OrderTimeoutRate | order-service | http_5xx_rate | 1% | 3m | P1 | service_unavailable.md |
| SlowResponse | order-service | p99_latency | 800ms | 5m | P2 | slow_response.md |
| MQBacklog | payment-service | mq_lag | 10000 | 5m | P2 | slow_response.md |

## 处置约定

- 每条告警都有对应的处置手册（runbook），排查时先按手册执行，再按需扩展到其他文档；
- P1 告警 5 分钟内未响应需升级值班主管，P2 告警 30 分钟内未恢复需升级；
- 同一实例同类告警在冷却窗口内重复触发属正常现象，不重复派单。
