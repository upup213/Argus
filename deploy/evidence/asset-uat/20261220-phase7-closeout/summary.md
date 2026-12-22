# 第七阶段同一候选补充验收 · 2026-12-20

压测机独立 Docker 实例通过 46 项 Web 回归和 9 组回放断言。[上轮 62 项联合验收](../20261220-all-entry-review-fix/summary.md) 的原始记录已离线核对，本轮没有重跑这 62 项。四份报告的 JAR SHA-256 一致，均为 `f81a06e558644798a654db546342b943650b1a1b7e3520c3f244405b5ddad163`。回放包 `phase7-review-fixture.zip` SHA-256 为 `08dce7a839126d0ec4301317f4ef791e9bcaa5de0b658676261151542c05d3fe`。

[补充逐项结果](cases.csv) · [离线校验脚本](check.py) · [联合验收原始记录](../20261220-all-entry-review-fix/joint.json)

| 验证范围 | 结果与证据 |
|---|---|
| [Redis 双实例](redis-shared.json) | 16 项通过。A、B 双向跨入口追问和重启后追问各查一次现场。跨实例清空、换用户或会话、权限撤销、部署停用及歧义后追问均未读现场。两个键仅含版本和资产标识，剩余有效期均在 30 分钟以内，未等待自然过期。 |
| [单实例内存](memory-semantic.json) | 30 项通过。原 28 项外增加 `chat-location-follow-0` 和 `sse-location-follow-1`。在另一入口确认唯一部署后问“它在哪？”，两条均返回 `redis-solo`，各调用模型一次，其余四个入口零调用。随后分别询问十分钟抓取状态，各查一次现场。 |
| [原分析和共享回放](alert-regression.json) | 6 组既有断言验证手册绑定与隔离、事件恢复、手动 API 和飞书授权。3 组共享模式断言覆盖重复触发与恢复、拒绝和工具范围。共享模式产生 6 条唯一终态，获准 1 条仅查询一次 Prometheus，拒绝 5 条五类调用均为零。终态不另计用例。 |

Web 两套测试用合成问题调用真实百炼共 35 次。每个请求有唯一终态，5 次现场读取与独立 Prometheus 查询日志一致，均为 `up{job="redis-exporter",instance="redis-uat-1",argus_env="lab"}`，窗口 600 秒，步长 15 秒。上轮联合记录另有 8 次现场读取，8 条飞书队列记录关联同一已恢复事件。告警回放使用 PostgreSQL 16、合成模型和回环指标替身，不覆盖真实外部告警源和飞书投递。临时容器、网络和传输目录已清理，正式部署和回滚资源未动。

## 复验方式

在隔离 Docker 主机使用同一候选和匹配的测试包。告警回放无需模型凭据。后两条命令通过环境变量 `DASHSCOPE_API_KEY` 使用百炼。采集开启 `argus.observability.request-evidence=true`，日志单行配置为 `logging.pattern.level=%5p`。详见[双实例配置](../../../ARGUS-7-WEB-SHARED-FOCUS.md)和[告警回放配置](../../../ARGUS-7-AUTOMATIC-INVESTIGATION.md)。

```bash
python3 -B deploy/verify_alert_manual_joint.py candidate.jar phase7-review-fixture.zip --automatic
python3 -B deploy/verify_web_intent.py candidate.jar --shared-focus
python3 -B deploy/verify_web_intent.py candidate.jar --semantic
```

在仓库根目录运行 `python deploy/evidence/asset-uat/20261220-phase7-closeout/check.py` 可离线复核四份报告并重新生成本轮 CSV。脚本只核对已存证据，唯一终态和迟到调用由在线脚本检查。

## 第七阶段逐项结论

| 主计划条目 | 结论 | 依据与边界 |
|---|---|---|
| 统一任务 | 部分完成 | `DeploymentInvestigation.Task` 统一四类入口的部署调查，意图由任务类型隐含。按名称调用手动 API 时没有会话或事件 ID。咨询、资产和复盘仍单独分流，缺少通用任务。 |
| 意图、别名、指代 | 通过 | 联合记录覆盖 Redis 别名、复盘与变更拒绝。两套追问验证会话隔离、资产和现场分流。Redis 里无变更授权。聊天不执行变更。 |
| 上下文和工具授权 | 通过现有只读范围 | `ChatService` 只注册时钟并校验调用。Supervisor 注册前检查 `DeploymentAlertTool.admitted()`，执行时 `DeploymentInvestigation.execute()` 再核对授权与绑定。飞书复盘与证据读取沿用原事件，无新增现场读取。 |
| 分流检查 | 通过 | 咨询返回授权手册，位置追问返回资产，十分钟状态请求只查指定环境。否定、歧义、越权和跨会话检查有请求终态。 |
| 多入口及原告警回归 | 通过隔离验收 | 联合记录覆盖同一部署、报告、飞书待发送回执与恢复。既有告警回放通过。共享模式只读抓取状态，无法据此判断业务健康或根因。 |
