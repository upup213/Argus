# 第八阶段 Supervisor 历史案例回放 · 2026-12-20

候选 JAR SHA-256 为 `bbcd6c1f77c9305c7b8bc136879c7f74748d73dd891dfcbc7053f8fb37a51627`，回放包 SHA-256 为 `73689fed5bd1254c4be1095040c733070fb92872f7d37e8ecc7115798166610d`。本地 JDK 17 `mvn -o package` 运行 202 项，190 项通过、12 项按条件跳过、零失败。新增数据库回放在压测机独立 Docker PostgreSQL 16 执行。

[回放结果](memory.json) · [测试断言](../../../../src/test/java/org/example/alert/IncidentRecallReplayTest.java) · [开关与复现](../../../ARGUS-8-INCIDENT-RECALL.md)

| 回放 | 通过条件 |
|---|---|
| 生命周期 | 跨告警名称查询限定服务、环境、症状、版本和异常。确认后召回，纠正后仅出现 v2，撤销后为空，并保留三次操作记录。 |
| 同异常 | 取指标和日志后读取历史案例，Planner 可见 v2 引用，报告保留当前异常并写明根因待验证。 |
| 异常冲突 | 脚本选择追加现场 `ACTIVE` 指标，报告包含现场异常和实测指标，明确以现场证据为准。历史根因与处置正文未出现在模型输入和报告中。 |

`ALERT_ANALYSIS_INCIDENT_RECALL` 默认关闭。已启用的新工具用无参数调用，绑定当前事件和服务端观测的异常。只返回案例 ID、修订号和匹配状态。回放使用脚本模型、回环指标、合成日志和合成案例，不覆盖真实模型自主选择、同异常不同根因的真实演练、模型成本或误导率。

## 同一构建回归

[全入口 62 项](joint.json)、[Redis 双实例 16 项](redis-shared.json)、[内存 30 项](memory-semantic.json)和[原告警及共享告警 9 组回放](alert-regression.json)全部通过。[逐项结果](cases.csv)共 117 行，历史案例回放另列。五份 JSON 的构建哈希一致。飞书只校验隔离队列。压测机临时资源已清理，正式部署和回滚资源未修改，未发送外部通知。

```bash
python deploy/check_unified_task.py deploy/evidence/asset-uat/20261220-memory-supervisor bbcd6c1f77c9305c7b8bc136879c7f74748d73dd891dfcbc7053f8fb37a51627
```
