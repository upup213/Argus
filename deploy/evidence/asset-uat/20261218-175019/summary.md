# Argus 5.1 定向复验

运行编号为 20261218-175019。本轮仅复验 E2E-05 和 REG-03，原 5.2 记录不变。

- **E2E-05 PASS**
- **REG-03 PASS**
- 候选 JAR SHA-256 为 `03231b63aeeac4e9714ddd5c7487b63a5c715621ae25a928d5ceb70b3429e2a8`，上传后启动前再次校验为 `03231b63aeeac4e9714ddd5c7487b63a5c715621ae25a928d5ceb70b3429e2a8`。
- 正式 5.1 JAR 在两次临时实例操作前后摘要相同。所有写入均针对独立库和独立内存会话，测试端口只绑定回环。开启请求采集和 common INFO 的范围仅限验收容器。

## 正对照

真实隔离告警先于验收资产请求执行，使用真实模型及生产观测服务的只读查询。关联 ID 由告警事件和尝试号构成。五类入口覆盖通过。

| 告警关联 ID | model | planner | executor | prometheus | loki |
| --- | --- | --- | --- | --- | --- |
| alert-cfb02ae5-240a-495d-a1ac-24d3f3553528-1 | 4 | 4 | 8 | 2 | 1 |

## 请求终态和响应

| 用例 | 路径 | 请求 ID | HTTP | 同 ID 证据行数 | SSE 顺序 |
| --- | --- | --- | --- | --- | --- |
| E2E-05 | /api/chat | `retest-652f7d6fd51d4c35b09f3ec80bfdad79` | 200 | 1 | 同步 |
| E2E-05 | /api/chat_stream | `retest-e97b39780bcf421aacf51aa2ad238458` | 200 | 1 | session → content → done |
| REG-03 | /api/chat | `retest-ba1959d39e2245b2a386af6a58fcf6f7` | 200 | 1 | 同步 |
| REG-03 | /api/chat_stream | `retest-7bb2cb6b1a6e414fa6238ae42bfb8340` | 200 | 1 | session → content → done |

正确资产响应指向 HOST_SERVICE，部署为 deployment-seckill-01。Prometheus 标签为 job=seckill、instance=seckill-01，Loki 另含 service_name=seckill-app。完整脱敏响应见 results.json。原始终态及五项显式计数见 request-evidence.log。观察窗口从 2026-12-18T09:57:20.284100+00:00 到 2026-12-18T09:57:40.300167+00:00，采集覆盖容器启动至窗口结束。

首轮保留在 targeted.json。JAR 默认日志级别格式把消息和换行嵌入级别部分，Docker 为同一条日志消息输出两行，初始结果因终态重复未作签署依据。第二轮仅为隔离实例将 logging.pattern.level 设置为单行 %5p，重新执行正对照和全部资产请求。保留两轮证据，未对重复行去重后判定通过。

## REG-03 时间线（UTC）

- 告警事件 `9b99c4ff-5a50-4696-a330-180185de8f4a`，firing HTTP 202 回执时间 2026-12-18T09:57:17.007805+00:00。
- 请求前状态与取样时间为 {'time': '2026-12-18T09:57:17.229430+00:00', 'status': 'running'}，请求后为 {'time': '2026-12-18T09:57:17.246677+00:00', 'status': 'running'}。两次请求各自起止时间、实际分析起止 trace 见 targeted-single-line.json。时间包含关系检查通过。
- 分析终态为 {'time': '2026-12-18T09:57:20.267342+00:00', 'status': 'succeeded'}。同一事件收到 resolved HTTP 202，最终状态为 resolved，最终事件 ID 为 `9b99c4ff-5a50-4696-a330-180185de8f4a`。

## 清理与复现

清理校验通过。两轮临时容器、数据库、上传 JAR 均已删除。未发布，保留正式服务和回滚资源。未压测、未注入故障、未发送外部通知。使用已有 SSH 指纹记录校验，首次指纹未独立核实。

复现时按 ARGUS-5.1-5.2-RETEST.md 启动独立实例，同时使用单行 logging.pattern.level。先投递带隔离标识的 SeckillHttpErrors 合成告警，等待分析和恢复，校验五项非零。分别发普通聊天和 SSE，在第二个隔离告警进入 running 后再发一轮，以同一事件查询前后状态和 trace 为时间边界。抓取每个新请求 ID 的完整证据，检查恰好一条终态并检查迟到行。最后用相同告警指纹和起始时间投递 resolved，并按原事件 ID 复查。
