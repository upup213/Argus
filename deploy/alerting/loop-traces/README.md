# 连接池告警 Agent 行为审计

每个 txt 文件以事件 UUID 命名。日志合并 alert_trace_steps 与 feishu_outbox，首行事件时间为 UTC，其余按北京时间排序。# 为持久化步骤号。飞书 sent 表示发送接口成功，未验证已读。已省略凭据、消息正文、SQL 和原始日志。

| 文件前缀 | 场景 | 关键记录 |
| --- | --- | --- |
| fa023bbf | 原隔离故障演练 | #272 命中超时，#275 直接生成报告，#277 共调用四次 |
| 7d925e89 | 第一轮联调 | 第五轮回退，第六轮模型选择 P99 |
| aa7c52f6 | 第二轮联调 | 模型选择锁等待，业务指标回退 |
| 61713911 | 拒绝原因诊断 | 两次拒绝，均有程序回退 |
| e92c12d1 | 最终部署 | #514、#522 模型选择长事务与错误率，#518、#526 实际执行 |

后四次通过真实 webhook 投递标记为 drill 的合成告警，使用真实工具和飞书。未制造业务故障。没有样本不能推断没有错误。原故障的超时分支另外以 PlanCaptureInterceptorTest 覆盖。

## 如何跟读

1. webhook 接收后，attempt=0 的 db-* 是事务提交后自动抓取的独立快照。dispatch 认领后进入分析。
2. tools/scoped 记录实际可用工具组。routing 由 Supervisor 调度，decision/baseline 为固定检查。round 表示已经下发的轮数，next 表示即将执行的轮次。
3. decision/request 列出程序给出的候选。decision/model 表示模型输出通过候选校验；rejected 后的 invalid-fallback 只能算程序选择。executor/start 和结果才是实际调用记录。
4. 连接池调查用完六次工具预算后由程序汇总，不代表已查明根因。memory 为历史检索，supervisor/valid 为报告校验，persist/saved 为事件结果保存。飞书触发、分析、恢复独立排队。
