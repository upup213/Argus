# Redis 受控故障与跨服务关联

2026-12-22，演练 ID `redis-6ed66445ad`。时间均为 UTC。真实双机采集、Prometheus、Alertmanager 和常驻 Argus 完成双向关联与独立恢复。**Redis 自动分析未通过。**

## 方法与边界

演练前 5 个抓取目标在线，13 条规则健康，活动告警 0，近 3 分钟未观察到 API 请求增量。飞书关闭。使用 [临时规则脚本](../../../alerting/monitor/drill_rules.py) 保存配置，校验规则并预置 5 分钟自动回退。规则均带 drill=true，沿用 verified-51 的真实部署标签。

10:53:48 在业务测试机执行一次 Redis CLIENT PAUSE 8000 ALL。暂停影响该 Redis 的所有客户端，8 秒后自动解除。并发执行单次 Redis PING、应用健康检查和既有采集服务。PING 包含 Docker 调用开销，演练前、期间及恢复后依次耗时 0.084、8.091、0.064 秒。应用健康检查由 HTTP 200 变为约 2.06 秒后返回 HTTP 错误，再恢复至 HTTP 200。未记录中间错误码。未下单、未压测、未手工投递 webhook、未发送外部通知。

原规则要求较长持续时间或业务流量。本次仅用临时规则检测 45 秒窗口中 Redis 采集失败和 50 秒窗口内秒杀侧 Lettuce INFO 累计耗时增量超过 1 秒。实际观测分别为 0（采集标记最低值）和约 10.11 秒（累计增量）。常规 DependencySampleMissing 仅进入 pending。此次不覆盖原阈值触发、订单影响、自然事故或自动根因判定。

## 事件证据

| 事件 | ID | 触发 | 恢复 | 分析 |
|---|---|---|---|---|
| DrillRedisSampleTimeout | 3bb8085e-5b07-4a0e-8792-6b61e03b59f5 | 10:53:57.785 | 10:54:52.785 | retry → skipped |
| DrillSeckillRedisInfoLatency | 31f7b389-2f1c-4f43-b9aa-b82d10961c78 | 10:53:57.785 | 10:54:37.785 | succeeded |

触发中和恢复后分别调用两个事件的 `GET /api/incidents/{id}/dependencies?environment=verified-51`。每次均只返回对侧事件，依赖 seckill-to-redis，修订 6，时间差 0 ms。incident_members 对两事件计数为 0。两事件各有一次 firing 和一次 resolved，repeat_count 均为 2。常驻库由 19 条增至 21 条。

秒杀执行器 4 次 OK、2 次 NO_FINITE_DATA、1 次 EMPTY，报告通过校验。Redis 执行器 1 次 EMPTY、6 次 INVALID_SCOPE，监督器记录 unverified-evidence，分析失败进入重试，恢复后跳过。常规 PrometheusMetrics.query 固定使用 seckill，不能靠放宽实例白名单解决。需要独立绑定依赖指标与部署范围，并在规划时排除不适用的检查。

## 回退复查

两事件恢复后执行 restore，停止备用回退定时器。恢复前后原配置 SHA-256 均为 `b4ffeb43eeb20f06553976d7040c10cd9a6f762c9ef4d418b96de15c20782c05`，与部署基线逐字节相同。13 条规则健康，活动告警 0，5 个目标在线，应用 UP，Loki ready。业务机四个容器健康，重启计数均为 0，采集定时器 active。常驻 JAR 未变。
