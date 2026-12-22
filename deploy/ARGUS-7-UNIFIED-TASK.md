# 第七阶段统一任务与复验

`OperationTask` 由服务端创建。身份来自已验证的访问对象、飞书身份映射或告警配置。请求 ID 用于关联，不能授予权限。Web 会话、飞书群、事件和时间窗按入口携带，手动按名称调查只需请求 ID。工具执行时仍使用原有的授权检查。

| 入口 | 意图 | 允许范围 | 执行约束 |
|---|---|---|---|
| Web 普通聊天、SSE | CONSULT | MANUAL_READ | 手册检索受环境授权限制。继承部署时先读授权资产确认目标 |
| Web 普通聊天、SSE | ASSET | ASSET_READ | 只找有权访问的部署 |
| Web、飞书 | REVIEW | EVENT_READ | Web 要求明确事件 UUID 和环境读取权限，飞书校验群及身份 |
| Web | CHANGE | NONE | 拒绝执行，无法继承写权限 |
| 飞书 | REVIEW_EDIT | REVIEW_WRITE | 只允许审核角色按版本操作复盘，沿用消息去重与审计 |
| Web、手动 API、飞书、共享告警 | INVESTIGATE | PROMETHEUS_UP | 唯一有效部署及时间窗，执行前再次校验权限和绑定 |

普通闲聊、官方文档和查码沿用各自专用路径。澄清、无权限和重复消息可在生成任务前结束。一次请求可能先查资产再执行最终任务。`argus_task` 表示任务范围检查，实际调用次数以唯一 `argus_request_evidence` 终态和查询日志为准。

## 采集与脱敏

开启 `argus.observability.request-evidence=true`，设置 `logging.pattern.level=%5p`。在 HTTP 请求中传入 `X-Trace-Id`，告警按 `alert-<事件 UUID>-<尝试次数>` 关联。任务日志只标记身份、会话、事件、部署及时间窗是否绑定。不要用聊天正文、用户信息或凭据构造请求 ID。

```text
argus_task trace_id=manual-api-scoped source=MANUAL_API intent=INVESTIGATE scope=PROMETHEUS_UP request_bound=true actor_bound=true session_bound=false event_bound=false deployment_bound=true window_bound=true
```

## 复验

使用 JDK 17 构建 `mvn package`，按[全入口说明](ARGUS-7-ALL-ENTRY-UAT.md)准备匹配的回放包和预拉取镜像。仅在隔离主机执行。Web 模型用例需要通过环境变量提供 `DASHSCOPE_API_KEY`。本次新增的 `--check-tasks` 启用关联和范围断言，旧候选不支持此参数所检查的日志。

```bash
python3 -B deploy/verify_web_intent.py candidate.jar --check-tasks --all-entries fixture.zip --review-intents
python3 -B deploy/verify_alert_manual_joint.py candidate.jar fixture.zip --automatic
python3 -B deploy/verify_web_intent.py candidate.jar --check-tasks --shared-focus
python3 -B deploy/verify_web_intent.py candidate.jar --check-tasks --semantic
```

人工查询与 webhook 使用不同窗口。飞书只验证队列记录。原告警回放使用合成模型和回环指标。测试不改变模型意图与共享告警的默认开关。
