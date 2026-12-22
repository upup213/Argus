# 2026-12-22 双机监控及跨服务关联验收

**限定范围通过。** 两台测试机已常驻采集。实际资产和规则标签来自运行环境，告警回放在独立应用和 PostgreSQL 16 执行。未压测、未注入业务故障、未发送外部通知。未替换常驻应用，源码版本为 `c8849178fb6f1f568f09f809a8653eb7a2f11811`，JAR SHA-256 为 `554ad382206d8b8dd91bdf6fed35f76f46eab6ae5dc704db6c151416db72c227`。

## 常驻实测

| 检查 | 脱敏结果 |
|---|---|
| 业务机 | timer active、enabled，服务 Result=success、ExecMainStatus=0。Nginx 记录到 mTLS 采样 POST 返回 204 |
| Prometheus | seckill、redis、mysql、rabbitmq、argus-worker 全部 up=1。13 条规则配置校验通过、运行 health=ok，活动告警 0 |
| 三项依赖 | collected 和 healthy 均为 1。复查时样本年龄约 26.6 秒，Redis 连接数 3，MySQL questions 119845476，RabbitMQ 队列数 5 |
| 连续更新 | 重启采集桥前的 3 分钟内，三项依赖时间戳各变化 5 次，Worker 变化 17 次。最终复查 Worker 样本年龄约 6.2 秒 |
| 应用与日志 | 应用健康 UP。Loki 首次就绪检查 503，等待后返回 ready。本轮未验证新业务日志写入 |
| 资产 | verified-51 新增 3 个服务、3 个部署、3 条从秒杀指向依赖的边。重复执行校验 9 项，无新增。配置重跑保留原备份并跳过写入 |
| 路由 | amtool 测得 Worker → worker-local，Redis → argus。业务规则未来使用 verified-51 和对应服务标签，原 19 条事件仍全部属于 seckill |

## 隔离验证

- 将真实资产中的主机、四个服务、四个部署和三条依赖的必要字段导入临时库。读取实际抓取标签并叠加 SeckillRedisSlow 和 DependencyUnhealthy 的规则标签。使用模拟时间和 webhook，禁用分析与飞书。秒杀查询命中三条，三个依赖各只反向命中秒杀，依赖之间无横向误关联。四个事件 ID 独立，Redis 重发去重，逐个恢复返回原 ID，91 秒外排除，跨环境 403，incident_members 行数为 0。
- promtool 离线序列测试第 2 分钟命中五条预期告警，第 15 分钟全部恢复。隔离 Alertmanager 使用常驻 Worker 路由、缩短分组时间，向临时接收器发送三类合成告警，均记录 firing 和 resolved。测试网络及容器已清理。
- 本机及压测机接收器测试各 2 项通过，覆盖旧样本拒绝、过期清空、字段白名单、混合消息拒绝及日志字段限制。

## 尚未验证

没有自然发生的跨服务事件或常驻 Worker 告警，不能据此确认真实事故命中率或共同根因。依赖监控目前覆盖采样状态、健康检查和基础指标，不涵盖依赖内部全部异常。独立路由只写本地轮转日志，外部通知未启用。

[部署、复验和回退步骤](../../../alerting/monitor/README.md) · 压测机备份目录为 `/opt/argus/releases/20261222-183431-monitor`。后续管理 Prometheus 时须加载 monitor/monitor.yaml。
