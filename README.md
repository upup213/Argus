# Argus · 面向运维调查的 AI Agent

Argus 从一个问题或一条告警开始，沿服务依赖查找目标，选择指标、日志和历史案例，最后给出带证据的判断。模型负责决定**下一步需要知道什么**，后端负责限定**能去哪里查、还能查几次、已有证据能支持什么结论**。

[架构总览](#architecture) · [调查实录](#trace) · [意图与分流](#intent) · [ReAct 循环](#loop) · [记忆与上下文](#memory) · [工具系统](#tools) · [深度调查](#supervisor) · [知识与经验](#knowledge) · [自动告警](#alerts) · [评测与边界](#evaluation)

> **秒杀系统部署在哪，它依赖的几个服务最近五分钟是否正常？**
>
> 提问时没有人列出 Redis、MySQL 和 RabbitMQ。Agent 必须先查到依赖关系，才知道接下来该查谁。即便三个容器的健康检查都通过，它也还没有证据保证用户能成功下单。

这个问题贯穿下文。我们先看一条真实执行记录，再进入实现，解释模型如何选择动作、服务端如何控制执行，以及调查如何跨请求继续。

[工作台截图与使用指南](ARGUS-GUIDE.md) · [部署与接入](ARGUS-GUIDE.md#install) · [项目蓝图](ARGUS-BLUEPRINT.md) · [开发计划](ARGUS-PLAN.md)

<a id="architecture"></a>
## 1. 一个问题会经过哪些组件

Argus 有两条主要调查入口。**人在工作台提问**时，系统要理解目标、处理指代，必要时暂停等人选择。**监控系统触发告警**时，目标来自事件标签，系统需要处理重复投递、并发和恢复。两条路径共享调查能力，任务的生命周期各自独立。

```mermaid
flowchart TB
    W["Web 提问"] --> C["ChatController<br/>身份、会话与意图"]
    A["Alertmanager"] --> P["PostgreSQL<br/>事件、任务与租约"]
    C --> H["HybridChat<br/>外层调查循环"]
    P --> B["AlertAnalysisWorker<br/>异步分析任务"]
    H --> T["HybridTools<br/>位置、拓扑与状态"]
    H -->|查因| E["WebEvidence<br/>绑定部署与时间窗"]
    E --> S["Supervisor<br/>Planner 与 Executor"]
    B -->|自主调查| S
    B --> F["保存报告<br/>事件时间线与飞书"]
    H --> R["校验引用与覆盖范围<br/>生成 Web 答复"]
    S --> O["指标目录与日志探针"]
    T --> D["资产库与状态指标"]
    O --> M["Prometheus 与 Loki"]
    classDef agent fill:#d9f4ed,stroke:#13826e,color:#124638
    classDef store fill:#edf3ff,stroke:#6683be,color:#213f77
    class H,B,S agent
    class P,D,M store
```

上图的箭头表示调用方向。工具把结果交还调用者，再由调用者决定是否继续。**为什么有两层循环？** 问题里有两种不同的未知量。

- **外层决定调查范围。** “还缺哪个服务的状态？”这涉及资产、拓扑和用户目标。外层可以一次请求检查三个下游，也可以决定只查登记信息。
- **内层决定如何取证。** “Redis 的异常更值得查内存、阻塞客户端，还是关联日志？”这涉及指标目录、已取得的样本和剩余预算。只有进入查因路径才需要这组决策。

因此，普通部署查询可以直接拿到一条事实交给模型归纳。复合问题需要多轮探索。自动告警则可直接进入受事件范围约束的调查，跳过聊天的意图识别。

| 层次 | 核心实现 | 负责维护的状态 |
| --- | --- | --- |
| Web 入口 | [ChatController](src/main/java/org/example/controller/ChatController.java) · [WebIntentClassifier](src/main/java/org/example/controller/WebIntentClassifier.java) | 当前身份、会话、问题和意图 |
| 外层调查 | [HybridChat](src/main/java/org/example/controller/HybridChat.java) · [HybridState](src/main/java/org/example/controller/HybridState.java) | 本轮目标、可见对象、已查事实、预算 |
| 深度调查 | [SupervisorAiOpsRunner](src/main/java/org/example/agent/aiops/SupervisorAiOpsRunner.java) · [AiOpsExecutionContext](src/main/java/org/example/agent/aiops/AiOpsExecutionContext.java) | 当前计划、下一步候选、执行记录、停止条件 |
| 业务与授权 | [OperationTask](src/main/java/org/example/asset/OperationTask.java) · [AssetMetricCatalog](src/main/java/org/example/agent/tool/AssetMetricCatalog.java) | 来源、允许的操作、部署修订、指标和时间范围 |
| 异步事件 | [AlertAnalysisWorker](src/main/java/org/example/alert/AlertAnalysisWorker.java) · [AlertEventRepository](src/main/java/org/example/alert/AlertEventRepository.java) | 事件生命周期、领取者、重试和报告 |

技术栈以 Java 17、Spring Boot、Spring AI Alibaba 和 DashScope 为核心。PostgreSQL 保存可审计的业务状态，Redis 管理会话与缓存，Milvus 支持共享文档向量检索。Vue 工作台展示回答、证据、资产关系和事件时间线。

<a id="trace"></a>
## 2. 跟踪一次真实调查

回到开头的问题。下面的顺序依据[普通请求第 15 条记录](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L15)的工具、引用和计数还原。图中将同批读取合并展示，描述的是可观测动作与返回结果。

```mermaid
sequenceDiagram
    participant L as 外层循环
    participant M as 模型
    participant A as 资产与拓扑
    participant P as Prometheus
    L->>M: 问题与意图协议
    M-->>L: 复合任务 · 位置和下游状态
    L->>M: 原问题与可选部署
    M-->>L: ASSET 秒杀系统
    L->>A: 解析部署和主机
    A-->>L: 事实 1 · HOST_SERVICE
    L->>M: 已有事实 1
    M-->>L: TOPOLOGY 秒杀系统
    L->>A: 查有向依赖
    A-->>L: 事实 2 · 三个下游部署
    L->>M: 已有事实 1–2 与新目标
    M-->>L: STATUS 三个下游
    L->>P: 每个目标各查采集状态和容器健康
    P-->>L: 事实 3–5 · 三组采样摘要
    L->>M: 已有事实 1–5
    M-->>L: FINAL 回答与引用 1–5
    L->>L: 核对引用、目标覆盖和权限
```

| 决策之后 | Agent 新知道了什么 | 为什么还要继续 |
| --- | --- | --- |
| 查询部署 | 秒杀系统位于 `HOST_SERVICE` | 位置证据没有说明下游是谁 |
| 查询拓扑 | 下游有 MySQL、RabbitMQ 和 Redis | 依赖登记只描述关系，缺少最近的样本 |
| 批量读取状态 | 三个容器各有 21 个健康采样点，均未见不健康样本 | 需要把采样结果与用户问的时间、对象对应起来 |
| 生成回答 | 引用位置、拓扑和三项状态，共 5 条事实 | 引用校验通过，可以在容器健康这一范围内作答 |

**为什么 4 轮决策，模型却调用了 5 次？** 第一次模型请求用于分类。后续四次分别决定查位置、查拓扑、批量查状态、结束并回答。批量状态这一步覆盖三个目标，按目标计三次工具调用，每个目标又读两项指标。

| 统计口径 | 本例实测 | 从哪里看 |
| --- | ---: | --- |
| 外层决策轮数 | 4 | `report.rounds`，包含最终归纳 |
| 模型请求 | 5 | `report.models`，含分类 |
| 计入预算的工具调用 | 5 | `report.tools`，位置 1 + 拓扑 1 + 状态 3 |
| Prometheus 读取 | 6 | [请求终态](deploy/evidence/asset-uat/20261223-hybrid/terminals.jsonl#L15)，三个目标各读两次 |
| Planner / Executor / Loki | 0 / 0 / 0 | 这次只需状态检查，未触发深度调查 |
| 已报告用量与请求耗时 | 4,904 tokens / 6,008 ms | 单次实测，不能外推为延迟承诺 |

<details>
<summary>查看这一轮调查在工作台中的回答与证据</summary>

![智能助手将部署和健康状态归纳为回答，同时保留可展开的证据](assets/readme/investigate.png)

截图使用项目 Vue 工作台与脱敏示例数据，问答来自上述验收记录，证据展示作了简化。[同一问题的 SSE 记录](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L21)

</details>

<a id="intent"></a>
## 3. 意图识别决定开放哪些能力

“Redis 怎么排查”“Redis 现在正常吗”“帮我查 Redis 为什么变慢”提到了同一个对象。第一句可能只需要手册，第二句需要近期采样，第三句允许进一步调查。若把三句都交给拥有完整现场权限的模型，就很难保证用户只想咨询时不会触发取证。

[WebIntentClassifier](src/main/java/org/example/controller/WebIntentClassifier.java) 将自然语言压缩成 `Choice`。分类是一次独立、短输出的模型调用，复用标准聊天模型。后续决策仍会看到原问题和新证据。下面是按开头问题构造的**协议示例**，未留存的模型原始输出不作实测引用。

```json
{
  "kind": "COMPOSITE",
  "target": "NAMED",
  "service": "秒杀系统",
  "minutes": 5,
  "timeText": "五分钟",
  "needs": ["LOCATION", "DEPENDENCY_STATUS"]
}
```

`kind` 决定可用动作集合，`target` 说明是点名对象、承接上文还是尚无目标。`needs` 用于结束前核对覆盖程度。要求“查下游”并不会给调用者额外权限。

| 路径 | 代表问题 | 模型和程序怎样分工 |
| --- | --- | --- |
| 快速查询 `ASSET` | 部署在哪？ | 程序先解析部署，模型据此归纳，必要时补查资产信息 |
| 只读探索 `EXPLORE` | 哪些服务依赖 Redis？ | 模型可选清单、部署、拓扑和手册，不能读取实时指标 |
| 快速检查 `STATUS` | Redis 现在正常吗？ | 程序先核对部署与监控绑定，读取规定的状态指标 |
| 复合调查 `COMPOSITE` | 部署在哪，几个下游是否正常？ | 模型根据每轮返回的证据安排后续动作，必要时委托深度调查 |
| 深度查因 `RCA` | 为什么接口越来越慢？ | 先交给调查器，再根据观测补查关联告警、手册或经验 |
| 通用对话 `GENERAL` | 解释一下什么是连接池 | 独立的 [ChatService](src/main/java/org/example/service/ChatService.java) 使用有限会话历史，工具仅开放当前时间 |

**哪些地方仍有规则？** 明确的错误码、手册和官方文档查询保留专门入口。否定词、时间范围、权限和目标有效性也由代码校验。分类失败、要求执行重启、越权或不支持的时间范围都不能通过探索路径绕过限制。只有获准的只读问题才进入相应的循环。

这套混合调度对应新版 Web 的 `hybrid=true` 路径。旧客户端的资产快速查询仍可保持模型和现场调用全部为零。两种行为都有[对照记录](deploy/evidence/asset-uat/20261223-hybrid/summary.md)。

<a id="loop"></a>
## 4. 外层 ReAct 循环如何推进

在 Argus 中，ReAct 最重要的动作是**把工具返回值交回模型**。下一次模型调用可以看到刚查到的部署和样本，也可以看到尚未覆盖的目标。服务端只接收结构化动作或最终答复，调试时靠动作、观察和引用重建过程。

```mermaid
flowchart TD
    A["原问题 + 当前任务状态"] --> B["复查授权并生成可见目标"]
    B --> C["模型选择一个动作"]
    C -->|读工具| D{"工具、目标和预算有效吗"}
    D -->|越界| I["拒绝操作"]
    D -->|允许| E["执行并追加编号事实"]
    E -->|更新目标与缺口| B
    C -->|FINAL| F{"引用有效且覆盖问题吗"}
    F -->|通过| G["收窄结论并返回"]
    F -->|仍有缺口| H["反馈缺失项或限制为归纳"]
    H -->|仍有预算| B
    H -->|连续无进展| J["停止并说明缺口"]
    classDef stop fill:#ffefe7,stroke:#c78157,color:#733715
    classDef ok fill:#d9f4ed,stroke:#13826e,color:#124638
    class I,J stop
    class E,G ok
```

### 每次模型调用究竟看到了什么

[HybridChat.decide](src/main/java/org/example/controller/HybridChat.java) 每轮用系统协议和当前状态重组输入。下面是拿到拓扑之后的简化快照。部署名在此用短 ID 示意。

```json
{
  "问题": "秒杀系统部署在哪，它依赖的几个服务最近五分钟是否正常？",
  "意图": "COMPOSITE",
  "必须覆盖": ["LOCATION", "DEPENDENCY_STATUS"],
  "时间窗口分钟": 5,
  "环境": "lab",
  "目标目录": ["秒杀系统 app-1", "MySQL mysql-1", "RabbitMQ mq-1", "Redis redis-1"],
  "证据": {
    "1": {"工具": "ASSET", "目标": "app-1", "结果": "登记主机名 HOST_SERVICE"},
    "2": {"工具": "TOPOLOGY", "目标": "app-1", "结果": "依赖 MySQL、RabbitMQ、Redis"}
  }
}
```

真实输入还包含可用工具和描述。服务端会把下游集合减去已经读过状态的目标，最多提示三个待查部署。模型可以提出下面的动作。

```json
{"action":"STATUS","targets":["mysql-1","mq-1","redis-1"]}
```

执行后，`facts` 增加三条状态摘要。模型下一轮可以返回如下结构。

```json
{"action":"FINAL","answer":"秒杀系统部署在 HOST_SERVICE。三个下游最近五分钟的容器健康检查均通过。","sources":[1,2,3,4,5]}
```

这里有一个容易忽略的设计。如果模型声称三个下游都正常，`sources` 却只引用 `[1,2,3,4]`，那么即使第 5 条事实已经存在，`complete()` 仍会发现引用里缺了 Redis。服务端会要求补齐。若已有证据完整但输出格式反复出错，还可以移除工具和目标目录，只让模型归纳已有事实。

### 循环为什么会停

[HybridState](src/main/java/org/example/controller/HybridState.java) 把限制保存在任务上。一次深度调查会消耗外层剩余的模型与工具额度。暂停后继续也沿用原来的计数。

| 约束 | 实现与取舍 |
| --- | --- |
| 10 轮外层决策、20 次工具计费、24 次模型调用 | 三个计数分开。批量读取、分类、内层取证对各计数的影响不同 |
| 60 秒活动预算 | 等待用户选择不计入活动时间。同步外部调用还受自身超时影响 |
| 已报告用量达到 32,000 tokens | 阻止后续决策，最后一次可能越过阈值。未返回用量的调用另记 `unknownUsage` |
| 最多 40 个可见部署、单条事实截取 3,500 字符 | 限制输入规模。决策载荷超过 24,000 字符会停止，长证据存在截断风险 |
| 同一工具与目标去重 | `seen` 保存组合键。重复选择、参数无效或无效答案会消耗无进展次数，连续两次即停止 |
| 并行受限 | 提示模型每次选 1–3 个状态目标。后端最多接受 12 个，并拆成每批至多 3 个执行 |

预算耗尽时，系统可以返回已取得的事实并说明停止原因。**权限失效有不同处理**。混合循环捕获授权异常后会清空已收集的事实，避免在拒绝结果中泄露旧范围的数据。

<a id="memory"></a>
## 5. 记忆与上下文如何分开管理

考虑验收里的三句话。第一句问“秒杀系统部署在哪些主机上”，第二句改成“检查 redis 的状态”，第三句问“它最近五分钟的状态怎么样”。第三句需要继承 **Redis 这个对象**，重新计算 **五分钟这个窗口**，还要重新读取 **当前的指标**。把上次的回答当作本次状态，会错在时间上。

### 数据保存多久，何时可以进入模型

```mermaid
flowchart TB
    Q["本次请求"] --> C{"走哪条路径"}
    C -->|通用对话| G["最近的问答消息"]
    C -->|指代追问| F["已确认的部署"]
    C -->|回复卡片| A["暂停的任务快照"]
    G --> P["通用助手提示词"]
    F --> V["复查权限与资产版本"]
    A --> V
    V --> H["当前目标与编号事实"]
    H --> M["本轮决策输入"]
    K["手册和已审核经验"] -->|获准的检索动作| H
    O["Prometheus 与 Loki"] -->|当前窗口重新采样| H
    classDef memory fill:#edf3ff,stroke:#6683be,color:#213f77
    class G,F,A,H memory
```

| 记忆 | 存什么 | 何时使用和失效 |
| --- | --- | --- |
| 对话历史 | [RedisSessionStore](src/main/java/org/example/common/session/RedisSessionStore.java) 保存最近 12 条消息，通常是 6 对问答 | 通用助手构造提示词时读取，默认 24 小时滑动过期 |
| 会话焦点 | [WebFocus](src/main/java/org/example/controller/WebFocus.java) 保存环境、服务 ID、部署 ID 和版本标记 | 按账号与会话隔离，30 分钟有效。追问时重新授权 |
| 任务工作记忆 | [HybridState](src/main/java/org/example/controller/HybridState.java) 保存原问题、事实、引用、已尝试动作、发现的目标与预算 | 当前调查中逐轮更新。等待人工选择时随调查任务一起保存 |
| 暂停记录 | PostgreSQL 的 `web_investigation_wait` 持有候选、版本与恢复状态 | 有效期最长 15 分钟，成功核销一次。过期、取消或会话清理后失效 |
| 长期经验 | [IncidentService](src/main/java/org/example/alert/IncidentService.java) 读取有修订记录的已确认复盘 | 仅在符合范围和检索条件时召回。纠正与撤销影响后续查询 |

浏览器还有一份可选的加密历史，用于恢复界面。它可以显示旧对话，却不能恢复已经过期的现场授权和等待记录。飞书群命令用事件编号定位调查对象，群聊全文也不需要进入每次模型调用。

### “它”是怎样变回 Redis 的

1. **模型识别指代。** 分类器读当前问题，输出 `target=PREVIOUS` 和 `minutes=5`。它无需从一长串旧日志里重新猜测某个实例名。
2. **程序解析焦点。** 入口从会话快照取得上次确认的唯一部署，检查是否与当前指定的环境或部署冲突。缺少有效焦点时，需要重新确定目标。
3. **重新取证。** 本轮用新窗口访问 Prometheus。[第二个请求](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L2)的 15 分钟有 61 个采样点，[第三个请求](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L3)的 5 分钟有 21 个。两次各产生两次指标读取。
4. **防止旧请求覆盖新焦点。** 开始切换目标时生成版本标记，确认时比较版本再写入。Redis 实现用 Lua 原子执行这两步比较和更新。如果先发出的慢请求较晚结束，它拿着的旧标记已经失效。

### Ask 如何暂停，又如何在另一台实例上恢复

假设有四个可查部署，而用户只说“检查一下服务运行状态”。这时缺少的是用户想查的对象。至于“是不是 Redis 导致了超时”，Agent 应通过指标、日志和拓扑继续调查。

```mermaid
sequenceDiagram
    participant U as 用户
    participant A as 实例 A
    participant P as PostgreSQL
    participant B as 实例 B
    U->>A: 检查服务状态
    A->>A: 确认有多个获准目标，暂停计时
    A->>P: 保存任务、候选、已有证据与剩余预算
    A-->>U: Ask 选择卡片，结束本次请求
    U->>B: 同一会话选择 Redis
    B->>P: 校验身份、环境、版本和有效期
    B->>P: 条件删除等待记录
    alt 仅一行被删除
        B->>B: 复查授权与绑定，恢复剩余预算
        B-->>U: 取得新证据并回答
    else 已被消费或过期
        B-->>U: 拒绝重放，停止取证
    end
```

[WebInvestigation.resume](src/main/java/org/example/controller/WebInvestigation.java) 用 `questionId + taskId + revision + actor + session + environment` 和数据库时间约束同一条记录。两个实例即使同时读到旧状态，也只有一个能删除成功。模型运行期间无须保持这个数据库事务。

混合任务最多暂停两次。用户选“不确定”时，状态查询会停止。查因任务若仍能确定唯一部署，可缩小到该部署继续。等待期间部署被替换，服务端会检查版本，避免拿旧证据拼接新实例。

[实测第 11–13 条](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L11)依次覆盖普通请求暂停、SSE 续答、重复提交被拒。第三次请求五个观测入口均为零。图中的跨实例时序解释实现机制，这三条记录验证的是跨请求续答。

<a id="tools"></a>
## 6. 工具系统如何把自然语言约束成一次安全读取

模型面对两种粒度的工具。外层工具表达“我要什么事实”，例如 `STATUS`。内层工具表达“用哪项观测验证”，例如 `queryMetricRange`。把两个粒度拆开，模型就无需同时处理用户目标、PromQL 语法、租户隔离和采样边界。

### 外层动作目录

| 动作 | 返回的信息 | 关键限制 |
| --- | --- | --- |
| `INVENTORY` / `ASSET` | 已登记部署、主机及观测绑定 | 只展示有效资产。位置归纳前移除无关监控选择器 |
| `TOPOLOGY` | 本服务依赖谁、谁依赖本服务 | 两个方向都可发现目标，仅出边进入待查下游集合 |
| `STATUS` | 时间窗内的健康采样或抓取可达性 | 已授权部署，检查监控目录与目标绑定 |
| `ALERTS` | 窗口内匹配该部署的非演练告警 | 空结果没有证明服务健康的能力 |
| `MANUAL` | 已生效的环境手册片段及版本 | 按可访问环境检索，文档内容作为数据处理 |
| `EXPERIENCE` | 关联事件的历史复盘与适用条件 | 筛选已审核记录，最多返回三条去重案例 |
| `RCA` | 更深层的指标、日志、发现及证据缺口 | 一次委托选择一个目标，使用内层调查预算 |
| `FINAL` | 带引用的候选答复 | 只触发结果校验，不访问外部系统 |

[HybridTools.allowed](src/main/java/org/example/controller/HybridTools.java) 根据意图生成动作集合，[HybridChat.visible](src/main/java/org/example/controller/HybridChat.java) 结合点名对象、别名、指定部署和已发现的部署生成候选。每一步都需要同时满足动作允许、对象可见、访问获准三个条件。

### 从 Redis 这个名字到两条时间序列

```mermaid
flowchart TD
    B["Redis 的部署和修订"] --> D["AssetMetricCatalog<br/>匹配授权指标"]
    C["账号、环境与调查权"] --> D
    D --> E{"哪种状态检查"}
    E -->|中间件健康| F["COLLECTED<br/>采集成功了吗"]
    E -->|中间件健康| G["HEALTHY<br/>容器健康吗"]
    E -->|应用抓取| H["UP<br/>监控可达吗"]
    F --> I["WebStatus 校验采样与时效"]
    G --> I
    H --> I
    I --> J["STATUS 事实<br/>采样范围与结论限制"]
```

为什么要查 `COLLECTED` 和 `HEALTHY` 两项？采集器失联时，没有健康样本可能只说明采集失败。如果直接把它解释为容器宕机，Agent 会给出错误的调查方向。反过来，只有 `UP=1` 时，程序也只确认 Prometheus 能抓到目标。

[AssetMetricCatalog](src/main/java/org/example/agent/tool/AssetMetricCatalog.java) 将环境、服务、部署、`job`、`instance` 绑定到一个指标集合。查询时还会检查目标是否唯一、主机与服务是否有效，并把时间窗起点限制到相关资产当前版本生效之后。模型只需选择允许的编号。具体查询表达式由后端构造。

### 增加一种中间件，哪些代码能复用

以消息积压为例。假设采集器已经暴露了一条消费者延迟指标，模型只需知道 `LAG` 代表什么。对能用单条时间序列表达的观测，可以复用 `queryMetricRange`，把变化放在[指标目录](src/main/resources/metric-catalog.json)里。

| 层 | 更换中间件时的变化 |
| --- | --- |
| 采集 | 已有 Prometheus 序列就复用。新协议可能需要 exporter。多分区序列可先用记录规则聚合 |
| `profiles` | 定义指标编号、真实序列名和含义，供 Planner 选择 |
| `bindings` | 指定哪个环境、服务和部署可以使用这组指标 |
| `policies` | 如果允许从上游查下游，再列出允许的目标、指标和日志访问范围 |
| 执行器 | 单序列查询可复用。需要专门协议或语义的诊断，例如数据库锁等待，使用独立受限工具 |

还有一处关键区别。外层回答“所有下游的状态”时，可以按用户授权逐个发起状态检查。内层的 [AssetProbe](src/main/java/org/example/agent/tool/AssetProbe.java) 从源部署追查依赖时，则要求**授权策略与真实拓扑同时成立**，只沿一跳有效出边，目标须有唯一部署，依赖取证最多两次。它不会因为拓扑可见就取得整张图的现场权限。

[指标目录设计与扩展示例](deploy/alerting/monitor/metric-catalog.md) · [三类中间件的实测记录](deploy/evidence/asset-uat/20261222-catalog/summary.md)

<a id="supervisor"></a>
## 7. 深度调查里的 Supervisor、Planner 与 Executor

把开头的问题换成 **“请调查秒杀系统最近五分钟的运行情况，分析是否存在异常及可能原因。”** 这次重点变成查因。一次批量健康检查无法回答它。

[WebInvestigation](src/main/java/org/example/controller/WebInvestigation.java) 先确定部署或关联事件组。[WebEvidence.collect](src/main/java/org/example/controller/WebEvidence.java) 为每个目标建立独立的 `AiOpsExecutionContext`，绑定实例、观测窗口、指标目录和可用探针。一个事件组本轮最多调查三个部署，根据剩余时间分配预算。

```mermaid
flowchart TD
    S["Supervisor · nextRoute"] -->|需要计划| P["Planner 查看观测和候选"]
    P --> C["计划捕获拦截器<br/>解析或构造计划"]
    C -->|新 EXECUTE 计划| S
    S -->|计划尚未派发| E["Executor 构造工具调用"]
    E --> V["执行拦截器<br/>匹配、范围、去重、超时"]
    V -->|允许| T["执行一项工具"]
    T --> O["记录实测结果或错误"]
    V -->|拒绝| O
    O --> S
    C -->|证据够用| R["记录报告就绪"]
    R --> S
    S -->|FINISH| F["返回观测、发现和局限"]
    classDef agent fill:#d9f4ed,stroke:#13826e,color:#124638
    classDef check fill:#edf3ff,stroke:#6683be,color:#213f77
    class P,E,S agent
    class C,V check
```

### 谁真正做了决定

**Supervisor 调度。** [guardedRouter](src/main/java/org/example/agent/aiops/SupervisorAiOpsRunner.java) 实现了框架需要的 `ChatModel` 接口，但路由来自 `context.nextRoute()`。没有待派发计划就回 Planner，新计划只分派一次，报告就绪就结束。这样可以把顺序和终止条件写成可测试的代码。

**Planner 选下一项检查。** 受限调查中，[followUps()](src/main/java/org/example/agent/aiops/AiOpsExecutionContext.java) 根据已见指标、日志能力、可用依赖和剩余步数构造候选。前一步查到了样本，下一步才可能出现某个下游检查。已尝试过的候选会消失。模型在候选中选择，系统把选择展开成完整计划。

**Executor 执行计划。** 已批准且参数完整的读取可由 `guardedExecutor` 直接构造工具调用，仍经过执行拦截器。下面是简化的计划示例，展示候选 `UP` 展开之后的形状。

```json
{
  "decision": "EXECUTE",
  "step": "UP",
  "expectedTools": ["queryMetricRange"],
  "arguments": {
    "instance": "seckill-01",
    "metric": "UP",
    "start": "2026-12-23T09:00:00Z",
    "end": "2026-12-23T09:05:00Z"
  }
}
```

[PlanEnforcementInterceptor](src/main/java/org/example/agent/aiops/PlanEnforcementInterceptor.java) 校验实际工具和计划参数，使用[规范化调用指纹](src/main/java/org/example/agent/aiops/CallFingerprint.java)拒绝重复尝试。默认单工具超时 5 秒，累计两次计划不匹配会终止。超时、重复和计划不匹配都有各自的记录，不能冒充成功取证。

当模型给出无效候选时，[PlanCaptureInterceptor](src/main/java/org/example/agent/aiops/PlanCaptureInterceptor.java) 会记录拒绝原因。在候选决策分支中，程序可从当前许可列表选择回退步骤并标记 `invalid-fallback`。因此，“工具执行成功”和“模型自主选对工具”要分别评测。

### 一次查因请求的真实账单

[第 27 条 SSE 记录](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L27)中，外层只有两条事实，`RCA` 和 `ALERTS`。内层实际执行了三次 Prometheus 查询和一次 Loki 查询。

| 外层决策 | Planner 入口 | Executor 入口 | 模型调用 | Prometheus | Loki |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 2 | 5 | 8 | 8 | 3 | 1 |

这些数字不能相加当作模型调用总量。Planner 和 Executor 记录组件入口，固定计划可以由程序派发，工具返回也会经过执行链路。模型调用由独立观测点计数。

此次报告记录了 `HTTP_5XX_RPS=0`、`UP=1`、错误日志未命中，以及 `HTTP_5XX_RATIO` 没有样本。前三项仍无法补出缺失的比例指标。外层收到的是经拦截器记录的观测、程序生成的发现和缺口，再据此组织回答。

<a id="knowledge"></a>
## 8. 手册、向量检索与长期经验分别解决什么问题

出现连接超时时，运行手册可以告诉模型“通常应该检查哪些地方”，历史复盘可以说明“上一次为什么超时”，现场证据才说明“这一次实际观测到了什么”。Argus 对这三种信息采用不同的数据源和准入条件。

```mermaid
flowchart TB
    A["共享文档"] --> V["Milvus 向量检索"]
    B["配置的运行手册目录"] --> K["BM25 关键词检索"]
    V --> R["混合模式下用 RRF 融合排名<br/>可选重排"]
    K --> R
    R --> T["queryInternalDocs"]
    D["环境手册 · PostgreSQL"] --> S["生效版本快照"]
    S --> M["进程内 BM25<br/>可选手册向量增强"]
    H["已审核复盘 · PostgreSQL"] --> F["事件范围与最新修订过滤"]
    T --> X["调查参考资料"]
    M --> X
    F --> X
    X --> Y["结合本次指标与日志判断"]
```

### 共享资料与环境手册有两条检索路径

**共享资料。** [RetrievalService](src/main/java/org/example/service/RetrievalService.java) 支持纯向量、BM25、混合、混合加重排。向量检索适合措辞不同但含义接近的问题，BM25 有利于命中异常类名和错误码。两种分数的量纲不同，RRF 按排名融合，越靠前的结果权重越大。配置重排后，可用更昂贵的模型只对候选片段重新排序。

[InternalDocsTools](src/main/java/org/example/agent/tool/InternalDocsTools.java) 把这条链路封装为 `queryInternalDocs`。自主告警调查可以先用告警名和指标提示查询运行手册。Web 的深度调查跳过这一步固定检索，外层可以按需调用 `MANUAL`。通用聊天的工具集也不会自动获得内部文档读取权。

**环境手册。** [ManualCatalog.snapshot](src/main/java/org/example/asset/ManualCatalog.java) 查询 PostgreSQL 中本环境已发布且完成分片的版本列表，再与当前进程缓存比较。相同就复用，不同才加载生效片段并重建 [BM25 索引](src/main/java/org/example/service/Bm25Index.java)。索引包括词项到片段的映射、词频和片段长度，检索后可以还原到手册 ID、版本和片段序号。

例如，实例 A 发布手册 v2，实例 B 内存里还有 v1。B 下次检索会先发现版本列表变化，再用新片段重建索引。这个设计把版本一致性的依据放在数据库里，代价是读请求需要检查版本，且每个实例都有自己的内存消耗。当前缓存最多保留 8 个环境，每个环境超过 2,000 个生效片段会拒绝构建。

手册的可选向量增强由 [ManualVectors](src/main/java/org/example/asset/ManualVectors.java) 配置，向量按版本、片段和索引标识保存在 PostgreSQL 的 `knowledge_manual_vector`。这与共享上传使用的 Milvus 集合分开。模型切换后，旧向量与新查询向量不能仅凭维度相同就视为兼容。

### 经验如何写入，又怎样避免旧根因污染新判断

**写入。** 告警恢复只更新事件状态。若要形成可供后续调查使用的经验，工作台会将根因、适用条件、处理动作和验证结果作为复盘提案，由同环境另一名有写权限的用户审批。[WorkspaceManagement](src/main/java/org/example/alert/WorkspaceManagement.java) 拒绝提交人自行审批，确认、纠正和撤销都形成修订记录。

**召回。** [IncidentService.recall](src/main/java/org/example/alert/IncidentService.java) 从 PostgreSQL 查比当前事件更早的主事件，限制环境和服务，剔除演练与当前事件组。每条案例只看最新修订，确认或纠正后才有资格进入候选。调查路径还比较版本和症状标签，最多返回三条。跨告警名扩展匹配需要更强条件，包括本次现场实际观测到的异常类型。

**暴露给模型的数据量取决于入口。**

- Web 外层的 `EXPERIENCE` 从当前窗口内匹配部署的事件出发，返回历史原因、适用条件、处理方式和验证结果，并要求引用经验来源。
- 自动调查启用历史召回且满足条件时，[IncidentRecallTool](src/main/java/org/example/alert/IncidentRecallTool.java) 的候选工具只返回案例编号、修订号和异常是否一致。事件及异常来源由服务端绑定，模型无法指定任意事件去取案例。

### 一次值得保留的失败实验

项目用真实 `qwen-plus`、独立 PostgreSQL 和合成现场数据，比较打开与关闭召回时的工具选择。问题是，**工具明明注册了，模型真的会用吗？**

| 实验结果 | 对架构的影响 |
| --- | --- |
| [第二轮](deploy/evidence/asset-uat/20261220-recall-real-model-final/summary.md)中，开启组 3 次都出现历史候选，实际调用为 0 | 仅提供候选和预留预算仍会被提前结束绕过。这一轮无法计算历史误导率 |
| [后续策略复验](deploy/evidence/asset-uat/20261220-recall-real-model-policy/summary.md)中，开启组 3 次都执行了历史检查，全部由 `invalid-fallback` 触发 | 完成了策略要求，仍不能把这 3 次记作模型主动选择 |
| [双事件闭环](deploy/evidence/asset-uat/20261220-incident-loop/summary.md)中，首次无历史，复盘后第二次引用 v1 | 在另一组受控场景中观察到模型直接选择历史查询，报告保留“根因待验证” |

测试还覆盖了同为 `TimeoutError` 但根因不同、现场出现 `HandshakeException` 与历史冲突、旧案例已撤销三个场景。对调查系统来说，找到了相似案例和正确使用了案例，需要分别计分。

<a id="alerts"></a>
## 9. 告警如何触发一次无人值守调查

Web 请求以用户问题为起点。自动调查的起点是带有指纹、时间、标签和状态的事件。告警可能重复投递、先恢复后处理，Worker 也可能在模型请求途中退出。Argus 将**告警状态**和**分析状态**分开保存。

```mermaid
flowchart TD
    A["Alertmanager 推送"] --> B{"同一次告警吗"}
    B -->|首次触发| C["建立事件 · firing"]
    B -->|重复通知| D["更新重复计数和接收时间"]
    B -->|恢复| E["原事件转为 resolved"]
    C -->|启用自动分析| P["pending · 等待领取"]
    P --> L["running<br/>领取租约并记录尝试号"]
    L --> I["选择调查模式并执行"]
    I -->|结果通过校验| S["succeeded · 保存报告"]
    I -->|可重试| R["retry · 等待下次执行"]
    R -->|仍在触发且到期| L
    I -->|次数耗尽| X["dead · 保留失败原因"]
    E -->|仍在排队| K["skipped · 跳过过时任务"]
    classDef stop fill:#ffefe7,stroke:#c78157,color:#733715
    classDef ok fill:#d9f4ed,stroke:#13826e,color:#124638
    class K,X stop
    class S,E ok
```

### 一批相似告警，哪些工作可以合并

| 问题 | 机制 | 保留什么 |
| --- | --- | --- |
| 同一告警发了十遍 | [Webhook](src/main/java/org/example/alert/AlertmanagerWebhookService.java) 按 `fingerprint + startsAt` 识别同次发生 | 一个事件 UUID，保留重复次数和恢复时间 |
| 多条事件符合可信关联条件 | 开启关联后，在收集窗口内按可验证的关联键及事件组领取，共享分析 | 每个成员仍有自己的事件和分析轨迹 |
| Redis 和上游接口同时报错 | [IncidentDependencies](src/main/java/org/example/alert/IncidentDependencies.java) 根据事件时间、环境和资产直接依赖提出关联建议 | 保留独立事件与恢复时间，需进一步取证才能讨论因果 |
| 多个无关事件都在等待 | Worker 受并行度限制分批领取，默认并行度 2 | 每项任务独立计数、重试与完成 |

[AlertEventRepository.claimNext](src/main/java/org/example/alert/AlertEventRepository.java) 在短事务中选择可执行任务，使用行锁和 `SKIP LOCKED`，把领取与执行分开。优先照顾已等待超过 5 分钟的任务，再按紧急程度和创建时间排序。模型推理和外部查询在领取之后进行。

**Worker 崩溃如何恢复？** 运行超过 15 分钟的过期租约会在后续领取时检查。告警已恢复就转为 `skipped`，仍在触发且有剩余次数则进入 `retry`，尝试耗尽则进入 `dead`。旧 Worker 即使晚到，也必须匹配当前领导事件、运行状态与尝试号才能写回，避免覆盖新一轮结果。

### 主模型不可用时，还能做什么

[AlertAnalysisWorker](src/main/java/org/example/alert/AlertAnalysisWorker.java) 区分按部署授权的检查、事件简报与自主调查。模型容灾是可选的告警配置。云端主备可以承担调查决策，云端耗尽时停止继续扩展现场取证，本地 Ollama 可以基于已有统计生成带降级标记的简报。没有可用结果时仍需走任务重试。

[隔离联合验收](deploy/evidence/asset-uat/20261222-joint/summary.md)使用真实 Qwen、DeepSeek、Ollama、Prometheus 和 Loki，代理模拟主备错误。调用顺序受测试提示约束，因此它验证了切换、状态传递、保存与恢复。聊天和向量化有各自的配置，这次测试也没有衡量开放问题下的自主诊断水平。

### 为什么从 Redis 故障演练中长出了指标目录

[首次双机演练](deploy/evidence/asset-uat/20261222-redis-drill/summary.md)已经能关联 Redis 与上游应用告警，两个事件也都正常恢复，但 Redis 的自动分析失败。调查工具仍按应用指标范围校验，模型反复选择工具也拿不到合法的中间件样本。

后续实现把指标与部署绑定移入目录，增加直接依赖探针。在[跨服务回放](deploy/evidence/asset-uat/20261222-asset-probe/summary.md)中，Agent 先看到 Redis 命令耗时异常和日志中的超时记录，再选择 `dep1_COLLECTED`，发现 Redis 采集标记末值为 0。这次没有查询 MySQL 和 RabbitMQ。换成堆内存告警，同一个模型选择堆指标，没有向下游展开。

这组回放复用了演练期间的真实遥测，告警输入由测试构造。它说明模型能根据不同观测调整工具选择。是否查明了真实订单故障的唯一根因，仍需要独立的业务证据。

<a id="evaluation"></a>
## 10. 怎样判断 Agent 的表现

只读最终回答，容易把“没有错误样本”“没有查到数据”和“模型遗漏了该目标”混在一起。Argus 从任务和请求两个角度保存执行结果。

| 观察层次 | 记录 | 能回答的问题 |
| --- | --- | --- |
| 混合任务 | `report.path / facts / sources / rounds / tools / models / tokens` | 目标是否覆盖、结论引用了什么、跨 Ask 累计用了多少预算 |
| HTTP 请求 | `X-Trace-Id`、`steps` 和 `argus_request_evidence` | 这一条普通或 SSE 请求有没有进入模型、Planner、Executor、Prometheus、Loki |
| 告警处理 | 事件 UUID、尝试次数、`alert_trace_steps`、报告及恢复时间 | 哪次尝试完成、谁选了工具、是否发生回退或共享调查 |

[TraceIdFilter](src/main/java/org/example/common/TraceIdFilter.java) 在请求入口建立关联，异步响应通过监听器记录最终状态。[RequestEvidence](src/main/java/org/example/common/RequestEvidence.java) 把同一份观测上下文带到异步执行线程和批量状态读取任务。请求级采集需要启用，日志缺失不能直接推断调用次数为零。

### 生成答案之前，程序能验证哪些事

1. **来源存在。** `verified()` 检查引用编号、部分数字和标识符。提及主机时，需要资产或清单证据。包含深度调查时，答案必须引用这份调查。
2. **目标覆盖。** `complete()` 检查被引用的事实是否包含已声明的位置、点名对象状态、拓扑和已发现下游状态。模型一开始漏掉的需求，后续检查未必能识别。
3. **结论范围。** `scopedAnswer()` 在缺少日志、日志为空、只有抓取可达性或容器健康时补充限制。检查无法逐句证明因果关系，尤其无法证明没有采集到的业务行为。
4. **授权仍有效。** 返回最终结果前复查环境与已绑定部署。状态和日志查询按当时获准的目标执行。

混合分支的 SSE 会等回答校验完成后再交付完整内容和报告。这样做增加了看到正文前的等待时间，也避免先把可能被拒绝的结论逐字发给用户。

### 可以直接核对的证据

[2026 年 12 月 23 日联合验收](deploy/evidence/asset-uat/20261223-hybrid/summary.md)记录了 28 个 API 请求和 5 个浏览器聊天请求，33 个请求都有唯一终态，其中 20 个带工具证据的接口答复完成了模型归纳。等待选择、拒绝越权和阻止重放也是预期结果。这组数据覆盖已登记的服务，不能用来估算任意业务的根因定位准确率。

| 想验证的设计 | 直接读这些记录或测试 |
| --- | --- |
| 单次工具返回后能否继续调查 | [复合问题实测](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L15) · [HybridChatTest](src/test/java/org/example/controller/HybridChatTest.java) |
| 追问、目标不明和重复提交 | [WebIntentClassifierTest](src/test/java/org/example/controller/WebIntentClassifierTest.java) · [WebInvestigationTest](src/test/java/org/example/controller/WebInvestigationTest.java) |
| 计划违规和工具越界是否被拦截 | [PlanEnforcementInterceptorTest](src/test/java/org/example/agent/aiops/PlanEnforcementInterceptorTest.java) · [AssetMetricCatalogTest](src/test/java/org/example/agent/aiops/AssetMetricCatalogTest.java) |
| 历史经验是否干扰判断 | [真实模型开关对照](deploy/evidence/asset-uat/20261220-recall-real-model-policy/summary.md) · [事件回放测试](src/test/java/org/example/alert/IncidentRecallReplayTest.java) |
| Worker 遭遇重复投递、租约过期和失败重试 | [告警可靠性验收](deploy/evidence/asset-uat/20261222-alert-reliability/summary.md) · [PostgreSQL 16 验收](deploy/evidence/asset-uat/20261221-pg16/summary.md) |
| 检索是否找全跨文档证据 | [检索评测报告](eval/检索评测最终报告.md) · [候选与重排实验](eval/retrieval-sweep/) |

仓库中保留了[脱敏请求](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl)、[终态计数](deploy/evidence/asset-uat/20261223-hybrid/terminals.jsonl)和[离线校验脚本](deploy/evidence/asset-uat/20261223-hybrid/verify.py)。它们可以复核调用、目标和引用是否一致。要评估新模型或新业务，还需要重新运行相同场景，分别看目标覆盖、无效调用、主动选工具比例、回退率、耗时与用量。

---

**继续阅读**　[架构蓝图](ARGUS-BLUEPRINT.md) · [主计划](ARGUS-PLAN.md) · [混合调度实现说明](deploy/ARGUS-10-HYBRID.md) · [工作台、部署和 API 指南](ARGUS-GUIDE.md) · [Apache License 2.0](LICENSE)
