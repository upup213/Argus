# Argus 第七阶段共享调查隔离验收

候选 JAR SHA-256 为 `d60186d10baa064a9d8be6aff424bee1ebf749d0ebc32c39948ba788114da42c`。

| 验证 | 结果 | 证据 |
| --- | --- | --- |
| 本地 Maven 构建和测试 | 180 通过，10 项按环境条件跳过 | `mvn -q -Djacoco.skip=true package` |
| 压测机候选 JAR，隔离 PostgreSQL 与 Prometheus | 普通聊天和 SSE 回归 26 项，手动 HTTP 接口 8 项，全部通过 | [逐项 HTTP 结果与查询日志](web-manual.json) |
| 压测机隔离 PostgreSQL 告警与飞书回放 | 6 组断言通过，触发、分析、恢复保持同一事件 ID | [回放结果](alert-feishu.json) |

HTTP 验收对每个请求核对唯一终态。普通聊天、SSE 和手动 API 的现场正对照各命中 Prometheus 一次，且只查询 `lab`。其余模型、Planner、Executor 和 Loki 计数均为零，拒绝与澄清用例的五类计数均为零。Prometheus 的真实查询日志与计数对应。相同的 `job` 和 `instance` 同时存在于 `shadow`，作为跨环境对照。

回放调用真实资产、事件和飞书待发送表，通过本地 HTTP 指标替身记录调用。按事件、按部署和飞书排查各触发一次精确查询。复本造成歧义、跨环境、撤销调查权限、绑定变更、重复飞书消息、错误群和缺少资产授权均没有新增请求。飞书回执携带同一事件 ID。模型为合成，未连接飞书，未发送外部通知。

隔离容器、网络和远端临时目录已清理。正式部署及回滚资源未修改。本批未重跑真实模型和 Redis 双实例验收，既有验收仍关联其原候选。自动告警本身接入共享任务和统一工具授权仍待开发。

[配置与复验步骤](../../../ARGUS-7-SHARED-INVESTIGATION.md)
