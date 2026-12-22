# Argus 第七阶段自动告警共享调查隔离验收

候选 JAR SHA-256 为 `51623a5dc27520aba3b1ed4891a96761e5ae997572788bc41043baf00e3a0b4e`。

| 验证 | 结果 | 证据 |
| --- | --- | --- |
| 本地 Maven 构建 | 195 项中 184 项通过，11 项按环境条件跳过，0 项失败 | `mvn -q -Djacoco.skip=true package` |
| 压测机完整应用 | 26 项 Web 普通聊天和 SSE、8 项手动 API、2 项自动告警 HTTP 回放全部通过 | [逐项结果与 Prometheus 查询](web-manual.json) |
| 压测机隔离 PostgreSQL | 原 6 组告警、手动与飞书回放通过。另有 6 个新自动告警回放，1 个允许、5 个拒绝，全部通过 | [回放与终态](alert-feishu.json) |

完整应用使用独立 Docker 网络、PostgreSQL 16 和 Prometheus。允许的 Webhook 只查询目标环境一次，重复投递及恢复事件共用原事件 ID，恢复后分析报告保留。越权环境仍保存说明，五类调用均为零。每次自动分析按 `alert-<eventId>-<attempt>` 关联唯一终态，未发现迟到调用。允许样例的 Executor 计数为 2，分别对应发起固定工具调用和结束执行的 Agent 回合，实际 Prometheus 只请求 1 次，模型、Planner 和 Loki 计数均为 0。

回环指标替身补测了缺少或冲突的环境标签、撤销调查权和部署复本歧义。每个拒绝案例均无现场调用。回放中附带数据库快照和日志追踪标记，确认共享模式不会调用旧的数据库、Loki 或模型路径。飞书只验证待发送表，未联网发送。旧告警回放保留合成模型。Redis 双实例、真实意图模型和完整阶段联合验收本批未重跑。

隔离资源已清理。正式部署和回滚资源未修改。自动告警共享模式默认关闭，目前仅支持 Prometheus `up`，不替代深度根因分析。见[配置与复验](../../../ARGUS-7-AUTOMATIC-INVESTIGATION.md)。
