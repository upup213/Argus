# 故障复盘和长期记忆

所有请求使用 X-API-Key。当前共享密钥只验证访问权限，actor 是调用方填写的操作人，不能用于证明个人身份。请使用内网入口，不要在复盘中填写密码、令牌、个人信息或原始日志。

## 操作顺序

1. GET /api/incidents/{eventId} 返回 incidentId、version、events、timeline、history 和 suggestions。未合并事件以事件 ID 为故障 ID。时间线中工具步骤的 reference 对应 sequence，复盘操作对应 version。报告保存在关联事件上。恢复只更新事件状态。
2. POST /api/incidents/{incidentId}/changes 写入一次变更。版本从 0 开始，成功后递增。出现 409 时重读详情，核对归属、版本和复盘状态。示例仅供说明，保存前请核实证据。

```json
{
  "version": 0,
  "actor": "operator",
  "action": "CONFIRM",
  "reason": "已核对请求日志和连接池配置",
  "errorCode": "TimeoutError",
  "cause": "连接池被长事务占满",
  "appliesWhen": "等待数升高且空闲连接为零",
  "remedy": "缩短事务持有连接的时间",
  "verification": "复测等待数归零且请求成功"
}
```

3. CORRECT 提交完整替换内容。REVOKE 只需 version、actor、action、reason。撤销后重新确认使用 CONFIRM。旧版本保留审计，后续召回只选最新有效版本。已保存的报告是当时的快照，不随撤销重写。
4. MERGE 和 SPLIT 额外传 memberId。建议只包含同环境、服务、告警名和演练标记且前后 15 分钟内的独立事件。人工合并可以跨告警名，禁止跨环境、服务或演练边界。仅接纳没有复盘历史的独立成员，已确认的主事件须先撤销再改变归属。拆分保留原始告警、报告和步骤。
5. GET /api/incidents/{eventId}/memory?errorCode=TimeoutError 查询最多三条更早的同环境、服务和告警名案例。错误码匹配优先。自动报告只在 Supervisor 生成当前判断后追加历史信息，使用日志中提取的异常类名匹配 errorCode。不同类型标为冲突，无类型时标为待验证，均隐藏历史处置。相同类型也不代表根因相同。

环境取 environment 或 env，服务取 service 或 job。缺少任一项禁止确认。标签或注解 drill=true 的事件不参与正式记忆。隔离演练若模拟正式确认，必须使用独立库。未标记的演练无法自动识别。长期记忆由 PostgreSQL 查询复盘历史生成，不额外维护向量索引。

## 验收

[隔离测试脚本](incident_smoke.py) 依赖 Agent 主机上的专用测试容器 argus-memory-test、数据库 argus_memory_1217 和关闭的自动分析，在 /opt/argus 执行。脚本会创建测试事件和复盘记录。2026-12-17 通过确认、纠正、撤销、合并拆分、时间排序、鉴权、版本冲突、跨环境及演练隔离测试。

自动分析回放 0bef50d2-b33d-4fee-9b85-4a5a44548e05 使用隔离库中的模拟确认记录与实际历史健康指标。取得 61 个样本、日志为空、召回 1 条，未追加处置。正式库切换时复盘记录为 0。仍需验证相同异常类型不同根因、撤销与分析并发时的快照语义。

### 只读复盘

GET /api/incidents/{eventId} 的 events[].evidenceChain 按步骤序号展示每个成员的证据。sequence 对应原步骤，recordedAt 是写入时间，attempt 区分现场快照和调查轮次，stage 与 text 表示来源和摘要。指标窗口末值与取证时间不同。旧事件没有的快照不会补造。

reviewDraft 为所查事件生成飞书摘要，审核状态沿用主事件。群里 @机器人 输入 argus 复盘 事件UUID 即可读取。摘要过长时查看 API 完整链。此操作不执行确认、写入记忆或重新查询业务机。候选持锁者仍需结合请求和线程关联核实。
