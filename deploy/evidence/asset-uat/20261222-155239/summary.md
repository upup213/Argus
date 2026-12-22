# 2026-12-22 压测机常驻测试版升级

压测机 `/opt/argus` 已替换旧测试版。源码为 `9a2906e4745b1a757e8aac12df59fb8f046bbe4a`。独立工作树再次执行 `mvn -B clean verify` 成功，实际部署包 SHA-256 为 `f96e8920e0aa172c9a5f7a9f6bc717788a01b0f022cc0044b6475c6db6ce746e`。本地、上传后和运行容器内三处一致。[首次构建](../20261222-release-candidate/build.json)的摘要仅标识首次产物。两次构建未实现字节级复现，首次 JaCoCo 存在插桩和历史数据警告，不据此确认覆盖率。

## 常驻实例

- 仅重建 app，沿用数据库、Redis、向量服务和原有资产授权。健康检查 UP，升级前后 19 条告警逐条摘要一致。资产查询返回 200，跨环境查询返回 403。
- 用 real-reader 查询秒杀系统部署位置。普通聊天和 SSE 均返回已登记主机与实例，SSE 依次返回 session、content、done。两条请求各有唯一终态，模型、Planner、Executor、Prometheus 和 Loki 均为零。详见[脱敏结果](result.json)。
- 保留 `LOGGING_PATTERN_LEVEL=%5p` 和 `ARGUS_OBSERVABILITY_REQUEST_EVIDENCE=true`。为避免外发，原先开启的飞书已配置为 `FEISHU_ENABLED=false`。
- 旧包、原配置及 PostgreSQL 备份在压测机 `/opt/argus/releases/20261222-155239`。已检查备份目录清单，未执行恢复。若新版写入生效依赖，仅回退旧 5.1 包可能导致资产查询 HTTP 500。恢复旧库前须处理升级后的增量数据，恢复旧配置会重新打开飞书。

## 同包隔离复验

[七服务结果](compose.json)来自压测机无宿主端口的临时 Compose 栈。Milvus 使用已有镜像的镜像站标签。Prometheus 抓取自身作为合成目标，首次缺少 argus_env 返回 EMPTY，补齐 lab 标签后取得 2 个样本。原脚本查询 seckill 未能命中随机服务，空库也能复现。改用完整随机服务名并断言对应部署名，未修改 JAR。

1. Supervisor 模式分析成功，五类入口均有调用，见 supervisor_positive_control。脚本等待另一模式的 LOGS 步骤超时，此轮未验证恢复。
2. 新空卷设置 ALERTING_ANALYSIS_EVENT_ONLY=true 后完整通过。Redis 命中预置向量缓存，Milvus 写入并读回。Alertmanager 回放经模型分析，Loki 命中一条合成日志，恢复关联同一事件。应用重建后会话、向量和恢复状态保留。此结论限于事件模式。
3. 已删除临时项目及其卷、网络与目录。常驻实例健康 UP，重启计数为零。未压测、未注入故障、未发送外部通知。
