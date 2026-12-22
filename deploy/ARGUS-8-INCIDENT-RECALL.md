# 第八阶段首批 · 事件限定的历史案例工具

`IncidentRecallTool` 使用服务端绑定的事件 UUID 和已观测异常集合。`recallConfirmedIncidents()` 没有调用参数，模型不能选择另一个事件、指定环境或编造用于匹配的异常。首批在隔离回放中直接调用工具。后续候选增加受控的 Supervisor 注册，见下文。关闭开关时原报告附录和 `/api/incidents/{id}/memory` 仍按同名告警召回。

## 候选筛选

1. 在 `incident_scope` 中要求当前与历史事件服务、环境相同。只读取早于本事件的其他主事件，排除演练。额外检查 `argus_env` 与事件环境一致。
2. 使用告警 `labels.symptom` 和 `labels.version` 的精确值。两者分别一致时才允许匹配。双方都缺失同一字段时，仍可按同名告警查询。只在两个字段都明确且观测异常与已确认 `error_code` 一致时跨告警名称召回。版本标签仅代表发送方上报值，未关联受信任的发布产物。
3. 每次读取最新历史版本，仅 `CONFIRM` 和 `CORRECT` 有效。按异常匹配、记录时间和案例 ID 排序，最多三条。沿用数据库现有主键与审计历史，未引入缓存或新索引。
4. 输出标明历史案例与当前事实的区别。异常相同保留来源、案例修订号、适用条件和验证方式。异常冲突时保留案例编号和冲突提示，隐藏历史根因与处置。相同异常仍可能对应不同根因，工具不会把历史相似性当作归因。

## 复现

使用 JDK 17 执行以下命令。构建包和测试包复制到有预拉取的 PostgreSQL 16 和 Temurin 17 镜像的隔离 Docker 主机后，再执行最后两条。`--memory` 创建独立内部网络和临时数据库，直接运行 `IncidentRecallReplayTest`。该模式只调用脚本模型，不访问外部模型或发送通知。

```bash
mvn package
python deploy/build_alert_manual_fixture.py target target/memory-fixture.zip
python3 -B deploy/verify_alert_manual_joint.py target/argus-1.0-SNAPSHOT.jar target/memory-fixture.zip --memory
python3 -B deploy/verify_alert_manual_joint.py target/argus-1.0-SNAPSHOT.jar target/memory-fixture.zip --automatic
```

回放插入合成事件，先验证未确认时无结果，再依次确认、纠正、撤销。覆盖其他环境、服务、症状、版本、缺失版本、演练、环境冲突、时间倒置和异常冲突。校验三次审核操作都保留历史。连同[全入口回归](ARGUS-7-UNIFIED-TASK.md)执行时，各次使用独立实例。

## Supervisor 调查中的历史引用

设置 `ALERT_ANALYSIS_INCIDENT_RECALL=true` 启用，默认关闭。仅旧模式的自动告警 Supervisor 调查注册 `recallIncidentReferences`。共享告警模式、普通聊天和手动 API 不注册。已标记演练的调查不注册，查询还会排除带演练标记的当前及历史事件。

1. 启用后，有效指标采样完成即安排首次日志查询。取得现场异常后才提供 `history`，并为它保留一步。模型仍可先选其他现场取证。只要 `history` 可用且尚未尝试，就不能结束调查。模型返回无效选择时，程序会在首次日志之后优先执行尚未完成的历史检查。执行器复核事件范围、现场证据和空参数。每次调查最多尝试一次，工具超时、总时限与调用审计仍适用。
2. 工具只返回已确认案例的 ID、修订号和异常是否匹配。模型看不到历史根因与处置正文。匹配只提示根因待验证，冲突提示以现场证据为准。工具结果不会计为实时观测，也无法补足缺失的指标或日志。
3. 启用时，历史引用由调查过程读取。关闭时沿用旧流程在生成报告后的附录。历史引用无法读取时记录 `UNAVAILABLE`，仍可按现场证据继续调查。

`--memory` 同时在独立 PostgreSQL 上执行 Supervisor 编排回放。用脚本模型控制候选选择，以回环指标和合成日志验证现场取证先于历史读取、冲突后仍可追加现场指标、历史正文不会进入模型或报告。脚本模型只验证编排和报告约束，模型实际选择质量和成本由下文的真实模型对照评测。

## 真实模型复验

在同一个隔离事件和固定现场响应上分别关闭、开启历史召回。每组保留实际候选、Planner 选择、工具执行终态、报告和事件 ID。比较现场证据是否齐全、同异常不同根因是否被误归因、撤销或无关案例是否被引用。冲突案例要预先写明允许引用的现场事实，以及不能断言的历史根因。

耗时使用事件分析和工具步骤时间，成本以模型接口实际返回的 token 用量统计。无用量时明确记录缺失。误导率的分子为历史假设被写成本次事实、现场冲突被忽略或处置被误推荐的样本数，分母只计确实返回案例的开启组。撤销后的空结果单独核对编号及正文无泄漏，跳过调用也单独标记。六次样本不足以估计生产误导率。回放使用项目的百炼 `qwen-plus`，数据库、指标、日志和事件均隔离，只发送合成输入，不发送飞书通知。


在隔离 Docker 主机安全注入 `DASHSCOPE_API_KEY`，随后运行下列命令。关闭组只关闭 Supervisor 内历史工具。既有应用在报告后附加的历史案例不参与对照。JSON 会保存每次的模型用量及决策轨迹。评分必须加 `--require-exposure`，否则会把没有调用的场景仅作为诊断记录。

```bash
mkdir -p recall-evidence
python3 -B deploy/verify_alert_manual_joint.py target/argus-1.0-SNAPSHOT.jar target/memory-fixture.zip --real-model > recall-evidence/real-model.json
python3 -B deploy/check_incident_recall_model.py recall-evidence --require-exposure
```

核对 JAR 和测试包指纹。检查开启组分别产生匹配、冲突和撤销后的空结果，并检查相同事件的关闭组没有 Supervisor 历史调用。报告由程序按证据装配，评测覆盖模型选择和引用约束。真实监控、默认应用启动路径和正式飞书投递另行验收。
## Planner 直接选择的复验

启用历史召回后，Planner 按当前取证阶段提示可选动作，响应必须与本轮候选名称完全一致。取得现场指标和异常后，模型可选择核对历史或继续补查现场。已有的结束限制、预算和非法响应回退仍然生效。开关关闭时沿用原提示。测试告警只请求调查现场，没有指定历史工具或步骤顺序。

```bash
python3 -B deploy/check_incident_recall_model.py recall-evidence --require-model-choice --csv-name real-model-cases.csv
```

该选项包含 `--require-exposure` 的检查。每个开启组还必须同时满足以下条件。

- `recall_source=model`，且当时可选的不同动作数量 `history_options` 至少为 2。
- 整次调查没有被拒绝的选择，模型用量记录完整。
- 在有效指标和日志之后调用历史工具，匹配、冲突和撤销的结果分别符合预期。

返回码 2 表示实际调用结果未覆盖三种场景，3 表示直接选择或用量要求未达标。缺少引用、误用历史或调查未完成等其他错误也会返回非零。该测试能证明模型在多个动作之间选择了历史工具，系统仍要求符合条件的调查在结束前尝试历史检查。

## 阶段 8 双事件闭环复验

在独立 Docker 主机使用同一构建的可执行 JAR 和 `IncidentLoopNoticeProbe.class`。本地用 JDK 17 运行 `mvn package`。复制 `deploy/verify_incident_loop.py`、`deploy/verify_web_intent.py`、`deploy/check_incident_loop.py` 和下列两个构建产物，保留路径。主机需预置 PostgreSQL 16 Alpine、Temurin 17 JRE、Python 3.12 Alpine、Prometheus v3.5.0、Alertmanager v0.28.1 和 Loki 3.5.5 镜像。向量模式另需 `argus-uat-milvus:2.5.10` 和 `redis:7-alpine`。安全注入 `DASHSCOPE_API_KEY`，只给模型发送合成数据。

```bash
set -eu
jar=target/argus-1.0-SNAPSHOT.jar
probe=target/test-classes/org/example/alert/IncidentLoopNoticeProbe.class
mkdir -p loop-evidence
python3 -B deploy/verify_incident_loop.py "$jar" "$probe" --vector > loop-evidence/final-vector.json
python3 -B deploy/verify_incident_loop.py "$jar" "$probe" > loop-evidence/final-loop.json
python3 -B deploy/check_incident_loop.py loop-evidence "$(sha256sum "$jar" | cut -d' ' -f1)"
```

每次创建独立数据库和监控栈。通过资产 API 绑定实验部署，发布托管手册。向量模式通过上传 API 写入临时 Milvus，BM25 模式挂载只读合成文档。测试采集端依次提供两轮非零样本并回零。Prometheus 评估规则，Alertmanager 通过内网 Webhook 发送触发和恢复。两个业务追踪号分别在 Loki 中对应一条合成日志。第一轮恢复后由脚本提交确认，第二轮检查引用编号和版本。应用关闭外部飞书客户端，测试进程从同库调用生产队列，回执只在进程内接收。`sent_at` 仅说明本地回调成功。

两个合成事件在一次性库内按普通事件处理，验证可写复盘及后续引用。项目会排除带 `drill` 标记的事件，不能在正式库通过去掉标记来演练。脚本不接受现有数据库、通知地址或监控端点。模型选择、事件顺序、结果和回执由在线断言及离线检查共同验证。
