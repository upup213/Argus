# 资产指标目录验收

2026-12-22，压测机常驻测试版。应用提交 `8f44b8c53de99307f1f89b4e4533a8a53f9c3cc6`，JAR SHA-256 为 `98eaab75fed1df616bedd636720d200bf0ef78aaa2e99217fcafd81c338c21cd`。从独立工作树用 Java 17 执行 Maven clean package，229 项中 208 通过，21 跳过，无失败。上传及容器内校验摘要一致。

## 常驻复验

部署前备份至 /opt/argus/releases/20261222-190750，只替换应用。21 条既有事件状态与报告摘要不变。普通聊天和 SSE 资产查询各有唯一终态，模型、Planner、Executor、Prometheus 和 Loki 调用均为零。[部署记录](roll.txt)

通过测试 webhook 发送三条带 drill 标签和指标提示的合成告警，使用常驻模型、实际资产和真实 Prometheus 数据。模型每次选择两个指标后选择结束。六次取证返回 OK，零 INVALID_SCOPE，三份报告均通过监督器验证，恢复复用各自的事件 ID。[逐项轨迹](replay.txt)

| 资产 | 模型选择 | 观测 |
|---|---|---|
| Redis | COLLECTED、HEALTHY | 回放原演练时间 10:53:57.785 UTC。采集标记 61 点，最低和末值均为 0。健康标记只有 60 个有效点，不推断缺失时刻健康 |
| MySQL | THREADS_RUNNING、THREADS_CONNECTED | 各 61 点，末值分别为 2 和 6 |
| RabbitMQ | QUEUE_MESSAGES_READY、QUEUE_MESSAGES_UNACKED | 各 61 点，末值均为 0 |

常驻库复验后有 24 条事件，5 个目标在线，13 条规则健康，活动告警 0，应用 UP，Loki ready。未重新注入故障，未压测或发送外部通知。原 Redis 演练失败事件保留。该结果验证指标采集与报告，不证明真实事故根因或自然告警命中率。

## 回归与边界

- 新增 Kafka 配置示例通过本机脚本模型和 HTTP 指标替身运行 Planner、Executor 和报告流程。未接入真实 Kafka。拒绝非法表达式、跨环境、跨服务、跨实例、时间窗篡改、重复映射和资产撤销。
- 对 Maven 中依赖外部环境的部分用例另行在隔离 PostgreSQL 16 回放。[手册、共享授权和自动调查](automatic.txt) 与 [历史经验](memory.txt) 通过。使用测试模型和测试遥测，容器已清理。
- [接入说明](../../../alerting/monitor/metric-catalog.md) · [演练脚本](../../../alerting/monitor/verify_catalog.py)。脚本仅用于该测试环境，显式传入 --test-host 会写入及恢复三条演练事件，Redis 历史窗口依赖 Prometheus 保留期。
