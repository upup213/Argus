# 跨服务调查与资产日志联合验收

2026-12-22，双机常驻测试环境。应用提交 `bcd0e66c5215710d48b6c6640045444cd2dfcf94`，JAR SHA-256 为 `452c7bbbbbf62ae90b6897e7e54a79119831b6c57d8175068d7ff48f727b31cb`。独立工作树 Java 17 执行 Maven clean package，232 项中 211 通过、21 跳过，失败和错误均为 0。

## 验收结论

五条演练 webhook 使用常驻模型、资产、Prometheus 与 Loki，均为 succeeded、resolved，恢复沿用各自事件 ID，repeat_count 均为 2。没有再次注入故障、压测或发送外部通知。正对照重用 [Redis 演练](../20261222-redis-drill/summary.md) 的历史数据，告警名和指标提示为测试输入。此次没有验证自然故障发生率或自动判定共同根因。

| 案例 | 实测结果 |
|---|---|
| 秒杀 Redis 调用异常 | 模型选择 REDIS_INFO_WINDOW_SECONDS，窗口内 61 点，最后一点的 50 秒 INFO 命令累计耗时增量约 10.107 秒。Loki 错误筛选命中 16 条，其中 3 条含 timeout。模型随后自行选择 dep1_COLLECTED，Redis 采集标记末值为 0。没有查询 MySQL 或 RabbitMQ |
| 秒杀堆内存对照 | 模型查询 HEAP_BYTES、HEAP_RATIO，日志为 EMPTY，未发起跨服务查询 |
| Redis | COLLECTED 和 HEALTHY，健康有效点少于采集点，不据此断言缺失时刻健康 |
| MySQL | THREADS_RUNNING 和 THREADS_CONNECTED，末值为 2 与 6 |
| RabbitMQ | QUEUE_MESSAGES_READY 和 QUEUE_MESSAGES_UNACKED，末值均为 0 |

正对照的共同查询窗口为 UTC 10:38:57.785 至 10:53:57.785。Redis 采集失败与应用侧异常同时出现，存在直接依赖，不能单凭这一点确认 Redis 是根因。三项中间件均未配置日志绑定，已核对保存的报告包含这一限制。两个秒杀案例各有一次重复选择被拦截，程序依据已取得的证据结束调查，没有重复执行。轨迹仅截取每条详情的前 180 个字符。

## 权限与回归

- 新增本地测试验证直接依赖、未授权指标、缺少边、边撤销、重复部署、跨环境标签、预算和 Loki 混合流拒绝。新路径的拒绝测试使用测试资产及本地 HTTP，不修改常驻授权。
- 另在隔离 PostgreSQL 16 执行[手册和共享授权回归](automatic.txt)及[历史经验回归](memory.txt)。共享路径 1 次授权查询，5 次拒绝均未调用模型、Prometheus 或 Loki。这部分使用脚本模型和测试遥测。
- 压测机备份位于 /opt/argus/releases/20261222-210239。只替换应用，原 24 条事件状态和报告摘要不变。普通聊天和 SSE 资产请求各一条零调用终态。复验后 29 条事件，5 个目标在线，13 条规则健康，活动告警 0，应用 UP、Loki ready。临时上传文件与隔离容器已清理。

[模型决策与执行轨迹](replay.txt) · [部署与冒烟记录](roll.txt) · [配置及复验步骤](../../../alerting/monitor/metric-catalog.md) · [复验脚本](../../../alerting/monitor/verify_catalog.py)
