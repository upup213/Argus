# Argus 5.1 端到端 TRD 验收文档

版本 v1.0，编写日期 2026-12-18。

## 1 验收目标与结论边界

验证从用户输入“秒杀系统部署在哪”到授权资产解析、真实部署定位和观测标签返回的完整链路。同时回归原有告警调查链路，确认资产功能没有扩大调查范围或破坏既有能力。

本文以阶段 5.1 为交付范围。完整管理页面、服务依赖图、Git 错误码、统一意图路由和飞书资产查询属于后续阶段，不作为本次通过条件。自然语言只要求当前约定的部署问法，其余表达单独记录能力边界。

上一轮开发报告为本地 50 项测试通过。测试 Agent 必须重新执行，旧报告不能代替本轮结果。单元测试、模拟告警回放、真实双机验证分别给出结论。没有双机实证不能签署端到端通过。

本文是验收规范。发现缺陷先保存证据，不自动降低通过条件。测试 Agent 未获得修复任务时，不直接修改业务源码来使验收通过。

## 2 双机拓扑与事实确认

| 角色 | 连接来源 | 预期用途 | 必须核实的事实 |
|---|---|---|---|
| Agent 主机 | AGENT_IP | Argus 与压测能力所在主机 | Argus 进程、部署版本、配置来源和依赖连接 |
| 被测服务主机 | AVILIBLE_IP | 秒杀系统所在主机 | 实际运行服务、实例、副本、端口与采集标签 |
| 本地工作区 | D:/代码/SuperBizAgent-release-2026-05-17 | 源码、验收记录 | Git HEAD、未提交变更、构建产物摘要 |
| 业务资料 | D:/桌面/秒杀系统 | 业务源码和报告 | 部署定义与实际运行是否一致 |

保留变量名 AVILIBLE_IP 的原始拼写。两台主机可用于验证，不能把 Agent 主机自动当作秒杀系统的部署主机。Prometheus、Loki、PostgreSQL 实际运行位置需现场发现，不能由表格推断。

通过现有连接方式和凭据读取实际部署信息。可以查看进程、容器清单、健康状态和配置中的必要字段。禁止打印 .env、整份环境变量、凭据、实际地址或未脱敏完整日志。证据中使用 HOST_AGENT、HOST_SERVICE 等代号，必要的原始映射仅留在受控位置。

只读远端核实可先进行。测试副本部署、重启、配置写入、故障注入、压测和对外发消息需要任务授权覆盖。本文本身不授予破坏性操作权限。需要时把具体操作和影响提交给任务负责人，其余独立用例继续执行。

## 3 前置条件和环境隔离

- 阅读 ARGUS-STATUS.md、ARGUS-PLAN.md 的 5.1、ARGUS-ASSETS.md 及当前源码。保留现有未提交成果，不 reset，不恢复旧语料。
- 建立独立验收实例和 PostgreSQL 数据库，使用独立端口、测试账号与环境名 uat-a、uat-b。真实资产登记使用另一组单独命名的环境，禁止将虚构部署写成正式事实。
- 启用 alerting.enabled。资产接口复用告警数据库，未启用时资产服务不存在。
- 准备三个资产账号。writer-a 可写 uat-a，reader-a 只读 uat-a，reader-ab 只读 uat-a 与 uat-b。另备具有两环境写权限的测试初始化账号。
- 每个账号配置独立随机 token，并通过安全渠道注入。所有业务接口另需 X-API-Key。
- 默认不启用正式通知与记忆写入。告警回归使用隔离实例、隔离数据、隔离通知目标，禁止写正式记忆。
- 记录 PostgreSQL、Java、Maven、应用版本及构建摘要。记录源码工作区差异摘要，避免只记录 Git HEAD。
- 远端已有部署版本与本地构建不一致时，先标记版本差异。旧版本结果不能算新功能通过。

测试配置结构如下，密钥值禁止写入报告。

~~~yaml
argus:
  assets:
    users:
      writer-a:
        token: ${UAT_WRITER_TOKEN}
        environments: [uat-a]
        writer: true
      reader-a:
        token: ${UAT_READER_TOKEN}
        environments: [uat-a]
        writer: false
      reader-ab:
        token: ${UAT_READER_AB_TOKEN}
        environments: [uat-a, uat-b]
        writer: false
~~~

## 4 入口与接口契约

| 入口 | 请求 | 成功结果 |
|---|---|---|
| 资产管理 | PUT /api/assets?env=uat-a&expected=0 | HTTP 200，JSON 数字 revision |
| 资产列表 | GET /api/assets?env=uat-a | HTTP 200，按 ID 索引的版本对象，含停用项 |
| 资产解析 | GET /api/assets/resolve?name=秒杀系统&env=uat-a | HTTP 200，status、candidates、deployments |
| 历史查询 | 两个 GET 追加 at 参数 | UTC ISO 时间，返回该时刻有效版本 |
| 普通聊天 | POST /api/chat | API 包装体 data.answer |
| 流式聊天 | POST /api/chat_stream | SSE message 事件，JSON type/data |

统一使用 X-API-Key、X-Asset-User、X-Asset-Token 三个请求头。资产操作人由通过 token 校验的账号确定，不能信任请求体自报 actor。没有个人资产身份时应拒绝读取资产。

expected 是当前对象的 revision，不是固定从 1 递增的对象版本号。创建为 0，后续先 GET 再提交完整对象。修改采用全量替换，省略字段可能清空原值。

resolve 的状态应符合下表。

| 状态 | 含义 |
|---|---|
| OK | 有唯一可见服务，且存在有效部署 |
| AMBIGUOUS | 授权范围内有多个同名或同别名服务，deployments 为空 |
| UNKNOWN | 可见范围内未匹配服务，不暴露不可见候选 |
| NO_DEPLOYMENT | 找到服务，但没有有效部署 |

普通聊天请求体使用 {"question":"秒杀系统部署在哪？","id":"uat-assets-001"}。流式入口相同。SSE 按当前实现检查 session、content、done，禁止重复完成或完成后继续输出。

## 5 夹具与真实映射

先通过管理 API 在 uat-a 按主机、服务、部署顺序创建。

~~~jsonl
{"id":"host-test","kind":"HOST","name":"虚构验收主机","active":true}
{"id":"svc-seckill","kind":"SERVICE","name":"seckill","aliases":["秒杀系统"],"active":true}
{"id":"svc-other","kind":"SERVICE","name":"other","aliases":["其他服务"],"active":true}
{"id":"replica-a","kind":"DEPLOYMENT","name":"虚构副本 A","active":true,"host":"host-test","service":"svc-seckill","prometheus":{"job":"seckill","instance":"uat-instance-a"},"loki":{"job":"seckill","instance":"uat-instance-a","serviceName":"seckill-app"}}
{"id":"replica-b","kind":"DEPLOYMENT","name":"虚构副本 B","active":true,"host":"host-test","service":"svc-seckill"}
{"id":"other-a","kind":"DEPLOYMENT","name":"虚构其他服务","active":true,"host":"host-test","service":"svc-other"}
~~~

在 uat-b 创建同名 seckill 服务和“秒杀系统”别名，用于跨环境歧义。测试副本不启动真实业务、不向观测系统注入这些标签。

真实映射另行登记。至少交叉核对以下三类来源。

1. HOST_SERVICE 上实际进程或容器、部署配置、业务健康响应。
2. Prometheus 活跃 target 与其最终 labels，核对 job 和 instance。
3. Loki 实际日志流标签，核对 job、instance、service_name。

仓库当前选择器为 job=seckill，Loki 额外使用 service_name=seckill-app。seckill-01 仅是现有配置值，必须现场确认。确认来源、采样时间和部署版本后才能登记真实绑定。若 Loki 没有可确认的流，保留绑定缺口，不能编造值。

为实际资产设置稳定 ID，主机改名时不换 ID。仅登记已核实副本，禁止为了通过多副本测试虚构线上副本。

## 6 用例清单

每项必须填写执行时间、版本、环境、操作账号代号、请求摘要、HTTP 状态、响应断言、证据位置和结论。失败后保留现场，依赖失败的后续项标为 BLOCKED。

### 6.1 部署与数据库

| ID | 步骤 | 通过条件 |
|---|---|---|
| DB-01 | 在空测试库启动应用，再重复启动 | 事件表和 asset_revision 正常建立，索引存在，无重复 DDL 错误 |
| DB-02 | 用变更前版本事件脚本初始化另一测试库，保存事件及行数，启动新版本 | 旧事件字段、内容与行数不变，资产功能可用 |
| DB-03 | 同一对象创建、修改、停用、恢复，各保存 revision | 每次追加版本，旧版本保留，actor 正确，previous 等于前一 body |
| DB-04 | 两客户端读取同一 revision 后并发 PUT | 恰好一个成功，另一个 HTTP 409，无丢失更新 |
| DB-05 | 缺少 HOST 或 SERVICE、错误类型引用、跨环境引用 | HTTP 400，无新增版本，无部分写入 |
| DB-06 | 备份测试库后回退应用版本，保留资产表，再重新升级 | 旧事件功能可用，重新升级资产历史保留 |
| DB-07 | 在隔离实例让资产数据库暂不可用，再查询部署 | 明确失败，不回退调查，不返回伪造部署，恢复连接后可查询 |

数据库不可用测试仅对可控验收实例执行。可以使用独立测试实例配置不可达数据库代替停止共享数据库。

### 6.2 身份、权限与输入

| ID | 步骤 | 通过条件 |
|---|---|---|
| SEC-01 | 缺少或错误 X-API-Key 访问资产接口 | HTTP 401，无资产数据 |
| SEC-02 | 正确 API Key，缺账号、缺 token、错 token、伪造账号分别查询 | 每项 HTTP 403，无资产数据 |
| SEC-03 | reader-a PUT，writer-a 访问 uat-b | HTTP 403，数据库无变化 |
| SEC-04 | reader-a 不指定 env 解析重名服务 | 仅 uat-a 的候选和部署，不因隐藏环境返回歧义 |
| SEC-05 | reader-a 查询仅在 uat-b 存在的别名，再用历史时间查询 | UNKNOWN，不泄露 uat-b 的对象、标签、数量或存在性 |
| SEC-06 | reader-ab 不指定 env 查重名服务，再显式指定 uat-a | 先 AMBIGUOUS 且无部署，再仅返回 uat-a |
| SEC-07 | 空白名称、非法 ID、未知 kind、错误标签、非法时间、缺请求体 | HTTP 400，无堆栈、SQL、凭据泄露，无写入 |
| SEC-08 | 用其他账号名称但原账号 token 查询或写入 | HTTP 403，无越权 |
| SEC-09 | 客户端附带 actor 字段后写入 | 审计账号仍是认证账号，不能伪造 |
| SEC-10 | 未配置资产账号的实例访问资产功能 | 默认拒绝，不继承 API Key 的全库资产权限 |

重点风险为 GlobalExceptionHandler 的兜底异常处理可能将 ResponseStatusException 转为 500。SEC-02、SEC-03、DB-04 等必须经过真实 HTTP 请求执行。直接调用 Java 方法抛异常不足以证明 HTTP 状态正确。返回 500 应记录缺陷，不能按“已拒绝”算通过。

### 6.3 解析与生命周期

| ID | 步骤 | 通过条件 |
|---|---|---|
| AST-01 | 名称 seckill 与别名 秒杀系统分别解析 | 部署集合和标签相同，比较集合时不依赖顺序 |
| AST-02 | 查询 svc-seckill 与 svc-other | 同一主机多服务正确隔离，无串服务 |
| AST-03 | 查询 seckill 两个测试副本 | 各副本出现一次，稳定 ID 不混淆 |
| AST-04 | 查询无绑定副本 | missing 包含 Prometheus、Loki，不生成全局选择器 |
| AST-05 | 查询未知服务 | UNKNOWN，空部署 |
| AST-06 | 停用 replica-a 后当前查询，再恢复 | 停用排除该副本，恢复恰好出现一次 |
| AST-07 | 停用 host-test、恢复，再停用服务、恢复 | 当前解析排除受影响部署，列表保留停用版本，恢复无重复 |
| AST-08 | 保存停用前后的数据库时间，分别按 at 查询 | 每个时刻匹配当时版本，停用前部署仍可定位 |
| AST-09 | 同一环境另一服务复用同一别名 | AMBIGUOUS，不擅自选择第一个服务 |
| AST-10 | 更改主机名称和观测标签 | 当前查询新值，历史查询旧值，ID 不变 |
| AST-11 | 连续修改后立即当前查询 | 始终看到已提交的最新版本，应用时钟差异不造成旧版本可见 |
| AST-12 | 有服务但全部部署停用 | NO_DEPLOYMENT，不称为未知服务 |

历史时间以数据库时钟及 revision.since 取证。避免仅用客户端时间取停用边界。同一数据库时钟刻度内的多个写入单独标注边界精度，不能用随机等待掩盖失败。

### 6.4 聊天入口与无调查副作用

| ID | 步骤 | 通过条件 |
|---|---|---|
| CHAT-01 | 正确三类请求头，经 /api/chat 提问 秒杀系统部署在哪？ | 返回授权环境、服务、部署、主机和观测绑定，与 resolve API 一致 |
| CHAT-02 | 经 /api/chat_stream 同样提问 | SSE 完整结束，结果一致，只有一次 done |
| CHAT-03 | 缺少个人 token、未知服务、歧义、数据库错误分别提问 | 拒绝或明确说明问题，无模型补猜和诊断回退 |
| CHAT-04 | 输入 部署在哪里、部署在哪儿 与可选中英文问号 | 当前约定后缀正确命中，名称中的前后空白规范处理 |
| CHAT-05 | 检查这次请求涉及的模型、Planner、Executor、Prometheus、Loki 调用 | 资产解析请求全部为零次现场调用，只访问资产数据 |
| CHAT-06 | 查询资产后检查会话历史，再发送普通追问 | 资产回答未持久化进历史，不向后续模型泄露这次资产数据 |
| CHAT-07 | 未启用资产功能的隔离实例接收约定问法 | 明确提示未启用，无调查回退 |

CHAT-05 使用请求级调用跟踪、测试代理访问记录或有调用计数的集成测试取证。后台自动告警可能同时访问观测系统，必须按请求 ID 或隔离实例区分，不能直接比较全局日志行数。

resolveDeployment 目前带工具注解，由聊天请求线程直接调用，未加入共享模型工具池。不能因为存在注解就写成“模型主动选择工具”。

当前网页没有个人凭据输入，飞书未接资产路由。通过直接 HTTP 进入聊天接口验收。不要把 UI 或飞书资产查询写成已通过。

### 6.5 双机真实端到端

| ID | 步骤 | 通过条件 |
|---|---|---|
| E2E-01 | 只读核实两机角色和应用版本 | 证据能区分 HOST_AGENT 与 HOST_SERVICE，版本和本轮构建对应 |
| E2E-02 | 核实真实秒杀服务和最终采集标签，建立独立真实映射登记 | 每个字段有来源，无虚构副本、无主机倒置 |
| E2E-03 | 请求 Agent 主机上的新版本聊天接口，询问秒杀部署 | 回答指向实际 HOST_SERVICE，返回标签与现场事实一致 |
| E2E-04 | 授权测试方独立访问 Prometheus 核对精确标签样本，访问 Loki 核对精确日志流 | 真实观测对象与登记同一实例，记录时间窗口及脱敏证据 |
| E2E-05 | 将 E2E-03 资产查询的请求轨迹与 E2E-04 验证操作分开 | 资产请求自身零现场调用，现场核验操作有独立操作记录 |
| E2E-06 | 通过只读账号重复 E2E-03，并尝试不可见环境 | 可见部署正确，不可见环境不泄露 |
| E2E-07 | 对照真实部署数量与资产返回副本数 | 仅包括核实过且有效的实例，无夹具混入 |

E2E-04 的手工观测核对由测试 Agent 明确执行，不是资产请求触发的调查。未授权访问、没有日志流或版本未部署时标记 BLOCKED，并列出缺失条件。

### 6.6 原告警链路回归

| ID | 步骤 | 通过条件 |
|---|---|---|
| REG-01 | 重跑 AssetsTest、alert 包、agent.aiops 包 | 本轮测试通过，逐项记录跳过条件 |
| REG-02 | 使用既有隔离告警回放方法发送带测试标识的模拟告警 | 事件落库，正常调用原 Supervisor、Planner、Executor，保留 trace |
| REG-03 | 在回放期间查询测试资产，再正常恢复模拟事件 | 资产查询无诊断，原告警仍按原规则完成或恢复，无资产范围扩大 |
| REG-04 | 检查未授权 instance 与不安全标签输入 | 现有调查工具白名单和参数约束仍生效，资产录入不授予调查权限 |
| REG-05 | 比较正式事件、正式记忆与正式通知目标 | 测试未污染正式数据，未擅自发外部通知 |

模拟告警回放报告必须注明未制造真实业务故障。真实故障注入和压测不属于本次默认验收动作。缺少既有回放运行条件时，给出 BLOCKED，不能伪造结果。

## 7 执行方式示例

以下 PowerShell 只演示资产 HTTP 契约。地址、密钥从受控环境获取。关闭命令转录和 HTTP 调试输出，报告只保存脱敏响应。

~~~powershell
$headers = @{
    "X-API-Key" = $env:ARGUS_UAT_API_KEY
    "X-Asset-User" = "reader-a"
    "X-Asset-Token" = $env:ARGUS_UAT_READER_TOKEN
}
$name = [Uri]::EscapeDataString("秒杀系统")
$result = Invoke-RestMethod -Uri "$env:ARGUS_UAT_BASE/api/assets/resolve?name=$name&env=uat-a" -Headers $headers
$body = @{question="秒杀系统部署在哪？"; id="uat-assets-001"} | ConvertTo-Json
$answer = Invoke-RestMethod -Method Post -Uri "$env:ARGUS_UAT_BASE/api/chat" -Headers $headers -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($body))
~~~

负向用例必须捕获 HTTP 实际状态及脱敏响应，不能让脚本在第一次非 2xx 时终止全部验收。PUT 请求使用 writer 凭据，先查询对象现有 revision。SSE 使用支持流式读取的客户端，保存脱敏事件序列。

本地测试选择器如下。数据库凭据及临时 PostgreSQL 的创建方式按当前环境安全配置。

~~~powershell
mvn.cmd "-Dtest=AssetsTest,org.example.alert.**.*,org.example.agent.aiops.**.*" test
~~~

AssetsTest.lifecycle 需要 ARGUS_ASSET_TEST 指向本机隔离 postgres 库及 argustest 角色。FeishuQueueTest 的数据库用例需要 ARGUS_TEST_JDBC 指向本机 argus_feishu_test 库、argus 角色和 ARGUS_TEST_PASSWORD。未设置时会跳过，必须记录，不能只报告绿色构建。

开发时 Java 24 曾触发 JaCoCo 不支持 class major 68。优先使用项目目标 Java 17。若临时跳过覆盖率以执行功能测试，记录具体参数和原因，功能通过不代表覆盖率门禁通过。

## 8 取证、缺陷与退出标准

建议输出到 deploy/evidence/asset-uat/<日期-运行编号>/，目录下只允许脱敏材料。报告需包含以下内容。

- summary.md，范围、版本、两机角色、总数和最终结论。
- cases.csv，每个用例的 PASS、FAIL、BLOCKED 或 NOT_RUN，附证据路径。
- defects.md，复现步骤、预期、实际、严重级别和影响。
- requests.jsonl，去掉全部密钥和真实地址后的请求响应。
- trace.md，从入口到出口的调用轨迹及零现场调用证据。
- migration.md，初始化、升级、回滚前后数据核对。
- cleanup.md，测试对象和隔离资源清单、清理结果及遗留项。

每条轨迹至少含运行编号、请求关联 ID、入口、认证主体代号、授权环境、资产解析输入、输出状态、读取版本、模型调用次数、诊断调用次数、响应摘要。程序路由、模型决策、错误处理分别描述。未知的数据写未知。

缺陷优先级建议如下。

| 级别 | 判定 |
|---|---|
| P0 | 跨环境或跨账号泄露、凭据泄露、正式数据破坏 |
| P1 | 真实部署定位错误、越权写入、查询触发调查、历史错误、升级破坏数据、核心流程不可用 |
| P2 | HTTP 状态与契约不符、SSE 完成语义错误、审计信息缺失 |
| P3 | 不影响判断的展示问题 |

安全隔离相关用例、数据库升级、核心资产查询和双机事实验证均须通过。任何开放 P0/P1 阻止验收通过。HTTP 状态错误等 P2 仍须如实判为 FAIL，未经负责人明确接受，不得签署“全部通过”。

结论使用通过、有条件通过、失败或受阻。有条件通过必须列明负责人接受的缺陷，测试 Agent 无权自行豁免。缺少远端权限或部署条件时标受阻，并给出已完成的本地结果。

## 9 清理与交接

先导出脱敏证据和独立测试库备份。停止验收实例后清理其专属数据库、容器或 schema，不删除共享数据库。真实登记若需保留，列明对象及负责人。不要通过删除审计版本清理正式环境中的对象。

不撤销他人配置、不重置工作区、不恢复旧语料。若发生过经授权的远端变更，按变更清单逐项恢复并验证健康。

将报告返回负责人，包含复现命令、所有未执行项的具体阻塞和遗留资源。测试 Agent 不能仅回复“验收完成”。

## 10 可复制的测试 Agent 任务

请依据本文件执行 Argus 5.1 验收。先检查当前代码、工作区差异和双机部署事实，保留已有成果。AGENT_IP 为 Agent 兼压测主机，AVILIBLE_IP 为被测服务主机。凭据仅用于连接，不输出实际地址、.env 或 token。

先执行独立测试库和只读远端核实。未经任务授权覆盖，不做远端部署修改、重启、压测、故障注入或外部消息发送。可继续的独立用例先完成，阻塞项逐条记录。

按本文件准备隔离夹具，经真实 HTTP 验证接口、权限、冲突、历史、聊天与 SSE，再完成真实映射和双机链路验证。重点验证异常是否被错误转成 HTTP 500。不得把直接 Java 方法测试当作 HTTP 验收。

输出逐项结果、脱敏证据、缺陷和清理记录。区分本地测试、模拟回放、真实部署，不把未部署或未执行写成通过。发现缺陷保留复现证据，本任务默认不修改业务代码。最后给出明确的验收结论和阻塞清单。
