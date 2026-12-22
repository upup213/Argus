# Argus 第七阶段 · 自动告警共享调查

## 配置与行为

- `ALERT_ANALYSIS_ENABLED=true` 启用自动分析。`ALERT_ANALYSIS_DEPLOYMENT_SCOPED=true` 选择共享调查，默认关闭，原告警分析继续使用既有配置。
- `ALERT_ANALYSIS_DEPLOYMENT_ACTOR` 填专用资产账号。该账号需要目标环境和 `investigate=true`，建议 `writer=false`。Webhook 发送者不能指定账号。入口仍需要合法的 Webhook Bearer 凭据。
- 事件要有 `environment` 或 `argus_env`，两个标签同时存在时必须一致。事件的 `job` 和 `instance` 必须唯一匹配当前环境内的有效部署。Prometheus 抓取序列需要 `argus_env` 标签，实例还需在 `argus.metrics.instances` 中。
- 查询窗口固定为告警开始前 15 分钟。Supervisor 只注册当前事件的部署抓取状态工具，执行前再次核对事件、账号权限和绑定。拒绝时保存同一事件的说明，不发起现场查询。重复触发和恢复保持原事件 ID。
- 共享模式只读 Prometheus `up`，生成基于样本的报告。该模式停用旧流程的 Loki、数据库诊断、数据库快照和模型分析。抓取状态不能证明业务正常或确定根因。旧分析模式仍可通过关闭此开关继续使用。本批没有数据库迁移。
- 普通聊天的 ReactAgent 只注册时钟工具，执行前检查工具名和空参数。普通聊天和 SSE 的现场读取仍走共享任务。

## 隔离复验

1. 执行 `mvn -q -Djacoco.skip=true package`，记录 JAR 的 SHA-256。
2. 执行 `python deploy/build_alert_manual_fixture.py target target/phase7-auto-fixture.zip`，生成回放测试包。
3. 在有预拉取镜像的隔离 Docker 主机执行 `python3 -B deploy/verify_alert_manual_joint.py <candidate.jar> <fixture.zip> --automatic`。这条路径使用隔离 PostgreSQL 和回环指标替身，校验事件关联和授权拒绝。飞书只查待发送记录。
4. 执行 `python3 -B deploy/verify_web_intent.py <candidate.jar> --automatic-alert`，启动完整应用和独立 Prometheus，回归普通聊天、SSE、手动 API，并用 Webhook 正反对照复验持久化和事件恢复。

HTTP 及告警尝试的终态采集使用 `argus.observability.request-evidence=true` 和 `logging.pattern.level=%5p`。告警的证据 ID 形如 `alert-<eventId>-<attempt>`。合法回放只查询一次 Prometheus，拒绝场景五项计数均为零。
