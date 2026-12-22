# 请求轨迹与现场核验

## 本地资产请求

trace.json 记录请求 ID、入口响应和 mock 调用计数。模型入口、ChatService、AiOpsService 为零。CHAT-05 还执行 verifyNoInteractions。该证据使用真实 HTTP 与 PostgreSQL，模型及调查入口采用 Mockito，不能直接推断远端所有出口均无调用。

CHAT-06 另验证资产回答不进入历史，普通追问读取空历史后才写入普通会话消息。

## 远端资产请求与现场观察分开

verification.json 的 requests 含真实普通聊天、SSE 和 resolve 的独立请求 ID。请求使用 verified-51 的只读账号，返回 deployment-seckill-01 和 HOST_SERVICE。

verified_facts 是验收脚本独立读取 Prometheus targets 与 Loki 精确标签流的结果。Prometheus 的 job 为 seckill、instance 为 seckill-01，目标主机核对 HOST_SERVICE。Loki 以同一 job/instance 加 service_name=seckill-app 核对，时间范围为采样时刻前 72 小时。

这些现场操作由验收脚本发起，没有归入资产查询本身的现场调用计数。

## 隔离模拟告警

事件 ID 为 8bbe0590-3f41-41aa-a795-dceab33f8769。入口返回 202，分析结果为 succeeded，恢复后状态为 resolved，恢复请求仍对应同一事件。

完整脱敏步骤在 replay-result.json。本轮出现的阶段及次数为 {"webhook": 1, "dispatch": 1, "analysis": 2, "supervisor": 2, "tools": 1, "routing": 14, "planner": 11, "decision": 11, "executor": 10, "usage": 5, "log-window": 1, "log-file": 1, "memory": 1, "persist": 1}。

回放期间资产请求 ID 为 uat51-replay-assets-42cf629d10084e169c999e74df1f2666，资产聊天成功。关联日志有 2 行，匹配诊断关键字有 0 行。这一观察不足以证明全部远端调用入口为零，因此 E2E-05 与 REG-03 保留 BLOCKED。

回放 trace 中 executor 的 EMPTY 表示实际返回空结果，不能据此声称采集到了故障证据。本轮没有注入业务故障，也没有使用模型生成结论替代现场事实。
