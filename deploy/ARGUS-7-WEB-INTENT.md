# Argus 第七阶段 Web 意图分流验收说明

普通聊天和 SSE 使用同一套分流及授权判定。首批覆盖托管手册咨询、资产查询和明确范围的现场只读查询。通用对话只注册时钟工具。原有错误码、显式查手册和显式查官方文档入口保留。

| 示例 | 处理方式 |
|---|---|
| `Redis 内存满了怎么排查？` | 从获准环境的生效手册返回带版本的内容。账户只有一个可读环境时可直接查询，多环境账户须填写 `环境=...`。 |
| `我们的 Redis 部署在哪？` | 按名称或别名查获准资产。 |
| `查这个 Redis 最近十分钟的情况 环境=lab 部署=redis-1` | 校验现场权限、环境、服务和部署，再读取该部署对应的 Prometheus 抓取状态。时间窗为 1 至 60 分钟。有且仅有一个有效部署时可省去 `部署=...`。 |
| `查它最近10分钟 环境=lab` | 当前需要明确服务名。不会从历史消息继承现场授权。 |

## 配置和复验

- `argus.assets.users.<actor>.investigate=true` 单独开启该账户的现场只读查询。请求仍需使用有效的 `X-Asset-User` 和 `X-Asset-Token`，环境必须在对应的 `environments` 内。授予资产写入权限不会自动开放现场查询。
- Prometheus 目标必须登记在部署资产上，`instance` 必须在 `argus.metrics.instances` 内。采集端应为时序附加可信 `argus_env` 标签。查询同时匹配 `job`、`instance` 和 `argus_env`。缺少相应时序时返回无数据。
- 证据采集开启 `argus.observability.request-evidence=true`，并使用单行日志格式 `logging.pattern.level=%5p`。复验时，每个请求在 `X-Trace-Id` 中传入不同的测试 ID。分别调用 `POST /api/chat` 和 `POST /api/chat_stream`，检查返回的请求 ID、正文和唯一 `argus_request_evidence` 终态。SSE 还要检查 `session`、`content`、`done` 顺序及 `async_worker=true`。
- 在压测机运行 `python3 -B deploy/verify_web_intent.py <candidate.jar>`。脚本使用已有本地 Docker 镜像，在内部网络建立真实 PostgreSQL、Prometheus 和候选应用。无需生产数据、模型凭据或任何已发布端口，结束时清理本次资源。

首批只读取 Prometheus 的 `up` 指标。读数表示监控抓取可达性。完整现场调查、日志、指代继承、复盘和飞书、手动 API、告警的统一接入仍待开发。第 5.1、5.2 和第六阶段的历史验收继续关联原构建。
