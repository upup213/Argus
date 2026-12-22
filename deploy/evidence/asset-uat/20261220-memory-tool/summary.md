# 第八阶段历史案例只读工具 · 2026-12-20

压测机通过独立 PostgreSQL 16 回放。合成案例只存放在临时库，未查询正式历史记录。JAR SHA-256 为 `9cfa4d075cd92ce93f9f0f38451dfe58e5cd7da586fb0b488ec263d05d3cc995`。测试包 SHA-256 为 `01c0a1ac9ce86951f2a3377deba2633965807798e0fe99ce9867f7017f7591da`。JDK 17 本地 Maven 运行 202 项，190 通过、12 条件跳过，零失败。依赖独立数据库的新增测试已在压测机单独执行。

[工具回放结果](memory.json) · [测试断言](../../../../src/test/java/org/example/alert/IncidentRecallReplayTest.java) · [配置及复验](../../../ARGUS-8-INCIDENT-RECALL.md)

| 回放步骤 | 结果 |
|---|---|
| 未确认 → 确认 | 未确认时为空，确认后新告警可跨名称命中旧案例 v1，带适用条件。原有按同名告警查询的接口仍不跨名称匹配。 |
| 范围收窄 | 服务、环境、症状或版本不同，版本缺失、演练标记、环境冲突、案例晚于当前告警、跨名称异常不符均不返回案例。 |
| 异常冲突 | 同名告警异常不同，显示冲突提示，隐藏历史处置。 |
| 纠正 → 撤销 | 同一工具再次读取只见 v2 和纠正后的原因。撤销后为空，三次审核历史保留。 |

多步检查由单个测试方法顺序断言。`memory.json` 保存成功标记和构建信息。工具只在测试中直接调用，尚未注册到 Supervisor。版本和症状依赖告警标签，未验证可信发布版本。未评测同异常不同根因的决策质量、模型成本或误导率。

## 同一候选回归

[全入口 62 项](joint.json)、[Redis 双实例 16 项](redis-shared.json)、[内存 30 项](memory-semantic.json)和[告警 9 组回放](automatic.json)全部通过。[逐项结果](cases.csv)包含上述 117 行，工具回放单列。飞书只查待发送记录，原告警分析使用合成模型与回环指标。未发布，临时资源已清理。

在仓库根目录可离线复核 5 份 JSON 并重建 CSV。

```bash
python deploy/check_unified_task.py deploy/evidence/asset-uat/20261220-memory-tool 9cfa4d075cd92ce93f9f0f38451dfe58e5cd7da586fb0b488ec263d05d3cc995
```
