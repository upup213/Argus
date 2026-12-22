# Argus 第七阶段 · 共享只读调查

## 入口与权限

普通聊天、SSE、手动 API 和飞书 `argus 排查 <事件 UUID>` 使用同一个部署调查服务。调查任务保存已验证主体、来源、可选会话、环境、服务、部署、时间窗、执行范围和可选事件 ID。当前范围是 `PROMETHEUS_UP`，查询以 `argus_env`、`job` 和 `instance` 精确限定。抓取成功仅代表监控可达。工具执行前会重新检查环境调查权限、部署状态、监控绑定，并重新核对事件是否仍能对应唯一部署。

手动入口为 `POST /api/ai_ops/investigate`，使用应用 API 密钥和 `X-Asset-User`、`X-Asset-Token`。资产主体需要目标环境及 `investigate=true`。下面两种请求体分别用于显式部署和告警事件。`minutes` 缺省为 10，可用范围为 1 到 60。

```json
{"environment":"lab","service":"Redis","deployment":"redis-1","minutes":10}
```

```json
{"eventId":"00000000-0000-0000-0000-000000000001","minutes":10}
```

事件必须具有 `environment` 或 `argus_env`、`job` 和 `instance`，两个环境标签同时存在时必须一致。无法匹配、匹配到多个有效部署或缺少权限时，现场查询不会执行。事件可以在恢复后继续作为部署定位依据，时间窗始终截至本次调查开始。原 `/api/ai_ops` 保持其既有分析流程。

飞书原有群和 OpenID 白名单继续生效。另需 `FEISHU_INVESTIGATION_ACTORS=ou_example=operator`，可用逗号分隔多条映射。映射到的资产账号仍需目标环境和调查权限。配置为空时，`排查` 会拒绝读取现场，`证据`、`复盘` 和复盘审核保留既有行为。上线前需为获准的飞书调查人员添加映射，并确认告警的环境标签和资产 Prometheus 绑定。普通聊天和 SSE 的模型意图开关与 Redis 会话配置保持原样。

## 复验

1. 用 `mvn -q -Djacoco.skip=true package` 生成候选 JAR，并记录 SHA-256。
2. 在具备预拉取依赖镜像的隔离 Docker 主机执行 `python3 -B deploy/verify_web_intent.py target/argus-1.0-SNAPSHOT.jar --manual-api`。脚本使用独立数据库、内部 Docker 网络及实跑 Prometheus。它会核对普通聊天、SSE、手动入口的请求终态和查询日志。
3. 用 `python deploy/build_alert_manual_fixture.py target target/phase7-shared-fixture.zip` 从 Maven 测试编译产物生成复验 ZIP。将 ZIP 和 JAR 放到隔离 Docker 主机，执行 `python3 -B deploy/verify_alert_manual_joint.py <candidate.jar> <fixture.zip>`。脚本在独立 PostgreSQL 中回放告警并检查飞书待发送记录，使用合成模型及回环指标服务。
4. 采集 HTTP 请求证据时设置 `argus.observability.request-evidence=true` 与 `logging.pattern.level=%5p`。每个 `X-Trace-Id` 应有唯一终态。现场正对照只有一次 Prometheus 请求，其他四类入口为零。拒绝和澄清场景的五类调用均为零。示例如下。

```text
argus_request_evidence trace_id=manual-api-scoped path=/api/ai_ops/investigate route=INVESTIGATE http_status=200 outcome=COMPLETE async_worker=false model=0 planner=0 executor=0 prometheus=1 loki=0
```

本批不变更数据库结构。自动告警分析仍走原流程，仅回放并核对事件 ID、分析和恢复。自动告警本身接入共享任务、统一工具授权和阶段联合验收仍待完成。
