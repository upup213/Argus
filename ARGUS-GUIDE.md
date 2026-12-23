# Argus 工作台使用与部署指南

本指南面向工作台使用者、部署人员和 API 接入方。想了解模型决策、记忆、工具和证据如何协作，请读 [Argus Agent 架构](README.md)。

[连接工作台](#connect) · [跟着案例调查](#walkthrough) · [理解 Agent](#agent) · [告警与飞书](#alerts) · [知识与复盘](#knowledge) · [从零部署](#install) · [接入业务](#onboard) · [调用 API](#api) · [验证与排障](#check) · [源码导航](#code)

> **试着问**　秒杀系统部署在哪，它依赖的几个服务最近五分钟是否正常？

![Argus 智能助手展示秒杀系统的部署位置、下游健康采样，以及展开的部署和依赖证据](assets/readme/investigate.png)

在[这次真实验收](deploy/evidence/asset-uat/20261223-hybrid/summary.md)中，Argus 查到了主机 `HOST_SERVICE`，再沿依赖关系找到了 MySQL、RabbitMQ 和 Redis。三个容器各有 21 个健康采样点，未出现不健康样本。

**这组证据能证明什么？** 五分钟内采到的健康检查结果都正常。要回答“用户能否成功下单”，还要看下单请求量、成功率、延迟和错误日志。这也是工作台保留原始证据的原因。

本文六张截图使用项目的 Vue 工作台与示例数据，环境统一为 `lab`。首图问答取自[验收记录第 15 条](deploy/evidence/asset-uat/20261223-hybrid/cases.jsonl#L15)，证据为便于阅读做了简化。新环境需要先登记自己的资产并接入监控。

| 你想做什么 | 从这里开始 | 做完后能看到什么 |
| --- | --- | --- |
| 公司已有 Argus，我想查服务 | [连接和权限](#connect) → [第一轮调查](#walkthrough) | 服务位置、调用记录和证据 |
| 我负责值班，想从告警追到恢复 | [告警事件与飞书](#alerts) → [知识与复盘](#knowledge) | 同一事件的分析、恢复和审核记录 |
| 我想自己搭一套 | [单机部署](#install) → [接入第一个服务](#onboard) | HTTPS 工作台、可查询的资产和监控目标 |
| 我想开发或接入其他客户端 | [混合调度](#agent) → [接口示例](#api) → [开发与测试](#check) | 普通响应、SSE 事件、可复查的请求终态 |

<a id="connect"></a>
## 1. 第一次连接工作台

### 打开正确的地址

已有部署时，向管理员取得 **工作台 HTTPS 地址**。独立部署由 Nginx 提供页面和同源 API。`9900` 是后端端口，使用独立 API 包时，直接打开它看不到工作台。

如果服务器仅监听回环地址，且你有 SSH 权限，在自己电脑的终端运行下面的命令。把 `user@agent-host` 换成实际 SSH 目标，保持窗口开启。

```bash
ssh -N -o ExitOnForwardFailure=yes -L 127.0.0.1:8443:127.0.0.1:443 user@agent-host
```

打开 [https://127.0.0.1:8443/](https://127.0.0.1:8443/)。使用自签测试证书时，先通过可信 SSH 连接核对证书指纹，再输入凭据。需要指定来源直连时，参考 [Nginx、IP 白名单与证书](deploy/alerting/web/README.md)。

### 三个输入框分别填什么

打开左下角 **系统设置**，找到 **连接与权限**。

![系统设置中的 API Key、资产账号、资产令牌，以及右侧当前连接和权限状态](assets/readme/connect.png)

| 界面字段 | 从哪里取得 | 有什么用 |
| --- | --- | --- |
| API Key | 部署方分配的 `APP_API_KEY` | 访问应用 API。只填这一项可使用通用聊天 |
| 资产账号 | 服务端 `argus.assets.users` 下的账号名，例如 `reader` | 标识操作人，决定可访问的环境 |
| 资产令牌 | 上述账号对应的 `token`，由管理员单独提供 | 验证该账号身份，按密码保管 |

**请勿在浏览器填写 `DASHSCOPE_API_KEY`。** 它是服务器调用模型供应商的密钥。三项连接信息也不要发到群聊、截图或 Git。自己部署的读者可以直接看[生成凭据](#credentials)。

1. 点击 **连接工作台**，核对右侧的身份、资产写入和现场调查权限。
2. 在右上角选择目标环境。先到 **资产中心** 搜索服务，确认名称和部署。没有数据时先看[业务接入](#onboard)。
3. 打开 **智能助手**，新建对话。先查登记信息，再查实时状态，方便区分权限问题和采集问题。

### 谁能查，谁能改

| 能力 | 条件 | 例子 |
| --- | --- | --- |
| 读资产 | 账号获准访问目标环境 | 查看服务、主机、部署、拓扑 |
| 调查现场 | 另需 `investigate=true` 和范围内的观测绑定 | 查询 Redis 最近五分钟状态 |
| 维护数据 | 另需 `writer=true` | 编辑资产、维护手册、提交复盘 |
| 管理策略 | 已配置的 `argus.workspace.admins` 成员 | 收窄普通用户权限、选择已配置的告警模型 |

写入权与调查权分别授予。管理员页面可以停用普通账号、缩小环境和能力范围。创建账号、发放新令牌、提高授权上限需要修改服务端配置。管理员自身仍受资产配置约束。

**对话记录**默认保留在页面内存。需要刷新后恢复时，在设置里点击 **启用并恢复本地历史**，加密保存最近 50 条会话。刷新后重新连接同一站点、账号和环境，再点一次该按钮。更换凭据、端口或清除站点数据可能使旧记录不可用。浏览器存档和服务端 Redis 会话各自管理，看到旧消息不代表服务端还记得上次的调查目标。

<a id="walkthrough"></a>
## 2. 跟着一个服务做调查

### 第一步，查清部署位置

在 **服务管理** 查看服务，再到 **资产中心** 点开一个部署。例如，“秒杀系统”是服务，`HOST_SERVICE` 是主机，`deployment-seckill-01` 是把两者连起来的一次部署登记。一项服务可以有多个部署。

![资产中心左侧是服务、主机和部署，右侧显示选中部署的 Prometheus、Loki 标签及关联资产](assets/readme/assets.png)

问一句 **“秒杀系统部署在哪些主机上？”**，再展开 **执行过程与证据**。回答中的主机应能在登记信息里找到。`job`、`instance` 和 `service_name` 是找到对应指标或日志的标签，通常只在核查证据时需要看。

### 第二步，沿着依赖关系排查

打开 **依赖拓扑**。从调用方沿箭头看向它依赖的服务。图中秒杀系统依赖 Redis、MySQL、RabbitMQ。这个方向决定了“查下游”和“谁会受影响”要走哪条边。

![依赖拓扑展示秒杀系统指向 MySQL、RabbitMQ 和 Redis 的三条直接依赖](assets/readme/topology.png)

可以在同一会话里按顺序提问。请把服务名替换成当前环境实际登记的名称。

| 直接复制这句话 | 应重点核对 |
| --- | --- |
| 秒杀系统依赖哪些下游服务？ | 查到的是登记关系。单问拓扑通常无需读取现场 |
| 秒杀系统部署在哪，它依赖的几个服务最近五分钟是否正常？ | 一条位置证据、一条拓扑证据、每个下游各一条状态证据 |
| 单独看看 Redis。 | 目标是否已从秒杀系统切到 Redis |
| 它最近五分钟的运行状态怎么样？ | 指代的对象、检查时间和实际采样数 |
| 帮我调查 Redis 最近有没有异常，分析可能的原因。 | 是否读取了适用指标，有无日志绑定，报告是否列出证据缺口 |

### 第三步，遇到选择卡片怎么办

只说 **“检查一下服务运行状态”** 时，如果有多个可选目标，Argus 可以暂停任务，列出你有权调查的部署。选择 Redis 并点 **继续调查**，也可手动补充、选择 **不确定** 或取消。你只需要说明想查谁，根因由 Agent 去找证据。

![智能助手展示范围选择卡片，当前选中 Redis 部署，底部可继续调查、不确定或取消](assets/readme/ask.png)

卡片最长有效 **15 分钟**，绑定账号、环境、会话、任务和版本。提交后只核销一次。恢复时会重新检查授权，并沿用剩余调查预算。已过期或切换环境时，请在正确环境重新发问。Web 近期检查默认看最近 15 分钟，明确指定时支持 1–60 分钟。

### 第四步，判断回答是否可信

- **执行过程与证据**按任务展示。展开后，从回答引用的编号回到工具、目标和取证内容。核对环境、时间、采样数量，尤其留意“无样本”和“未绑定日志”。
- **调用记录**按本次 HTTP 请求展示模型、Planner、Executor、Prometheus、Loki 五类入口。可跨多次请求完成的选择卡片，会让任务累计值和本次记录不同。
- **没查到错误**可能来自缺少日志、采样空窗或权限范围。确认业务可用性时，优先核对有流量时的成功率和延迟。

以首图为例，普通请求记录了 **4 轮决策、5 次模型调用、5 条工具证据、6 次 Prometheus 读取**。三项下游状态各读取两次指标。模型调用还包含分类与归纳，所以不能用证据条数推算模型调用次数。[查看原始请求计数](deploy/evidence/asset-uat/20261223-hybrid/terminals.jsonl#L15)

<a id="agent"></a>
## 3. Agent 如何决定下一步

意图识别先判断用户想查什么、目标是谁、时间有多长。简单查询走固定步骤，开放问题进入 **ReAct 循环**，即模型看过工具返回的事实，再决定补查还是回答。需要查因时，复用深度调查能力。

```mermaid
flowchart TD
    Q["用户提问或追问"] --> G["核对身份、环境与请求范围"]
    G --> I{"识别目标和意图"}
    I -->|一般对话| C["通用聊天与有限历史"]
    I -->|越权或超出支持范围| D["说明限制并停止"]
    I -->|目标有歧义| A["Ask 选择部署或事件"]
    A -->|用户补充后重新核验| G
    I -->|明确查询| F["查资产、手册或状态"]
    I -->|复合问题| M{"模型根据已有证据决策"}
    F --> M
    M -->|需要补查| T["受限工具读取拓扑、状态或告警"]
    M -->|需要查因| S["Supervisor 调度 Planner 和 Executor"]
    T --> E["返回编号证据"]
    S --> E
    E --> M
    M -->|可以回答| V["归纳并检查引用与覆盖范围"]
    V --> R["回答、证据及仍未知的部分"]
    M -->|预算耗尽或无进展| B["保留已查事实并说明限制"]
```

| 组件 | 负责什么 | 源码入口 |
| --- | --- | --- |
| 聊天入口 | 普通与 SSE 请求、旧客户端兼容 | [ChatController](src/main/java/org/example/controller/ChatController.java) |
| 混合调度 | 组织问题、模型决策、工具结果和答案校验 | [HybridChat](src/main/java/org/example/controller/HybridChat.java) |
| 工具目录 | 限制可选操作与可访问的部署 | [HybridTools](src/main/java/org/example/controller/HybridTools.java) |
| 任务状态 | 记录目标、证据、用量和剩余预算 | [HybridState](src/main/java/org/example/controller/HybridState.java) |
| 深度调查 | Supervisor 控制调查过程，Planner 规划取证，Executor 执行工具 | [WebInvestigation](src/main/java/org/example/controller/WebInvestigation.java) |

**可控性来自服务端约束。** 模型从已授权的目标里选择，无法自行指定其他账户、环境或任意 PromQL、LogQL。拒绝、否定、分类失败、无权限和非法时间范围不能绕到探索路径继续取证。聊天调查以只读为主。停用资产登记有独立的预览、确认和审计流程，停用登记不会停止服务器上的进程。

<details>
<summary>展开查看循环上限、已知局限和旧客户端行为</summary>

- 每个任务最多 10 轮决策、20 次计入预算的工具调用、24 次模型调用。活动时间预算 60 秒，等待用户的时间单独计算，外部同步请求受各自超时影响。
- 单次状态决策最多接受 12 个目标，每批并行最多 3 个。相同工具与目标去重，连续两轮无进展时停止。
- 已报告用量达到 32,000 tokens 后停止后续决策。最后一次调用可能跨过阈值，未报告用量单列。
- 部署候选目录最多展示 40 项。单条证据截取前 3,500 字符。复杂指代、别名或长日志仍可能影响覆盖。引用检查只能验证部分标识、数字和健康描述。
- 工作台默认发送 `hybrid: true`。旧客户端省略这一字段时，原资产快速查询仍可让五类入口全部为零。模型归纳需要服务端开关、客户端请求和相应权限同时满足。

详见[混合调度开关、协议和回退](deploy/ARGUS-10-HYBRID.md)。

</details>

<a id="alerts"></a>
## 4. 从收到告警到确认恢复

打开 **告警事件**，先看事件时间和当前状态，再看模型分析报告及取证时间线。报告描述取证时的现场，事件状态可能已在之后恢复。

![告警事件页展示已恢复的秒杀接口延迟告警、分析报告和四步取证时间线](assets/readme/event.png)

```mermaid
sequenceDiagram
    participant P as Prometheus
    participant A as Alertmanager
    participant G as Argus
    participant D as PostgreSQL
    participant W as 分析 Worker
    participant U as 工作台与可选飞书
    P->>A: 告警规则持续命中
    A->>G: firing 与告警标签
    G->>D: 校验并创建或更新事件
    G-->>U: 事件可见
    opt 开启自动分析
        W->>D: 领取任务与租约
        W->>G: 按授权查询指标、日志、手册
        W->>D: 保存证据和报告或安排重试
        G-->>U: 分析结果可查
    end
    P->>A: 告警条件解除
    A->>G: resolved
    G->>D: 更新同一事件
    G-->>U: 恢复时间与原事件编号
```

### 五个常见的值班问题

| 问题 | Argus 如何处理 |
| --- | --- |
| 同一条告警不停重发怎么办？ | 以 `fingerprint` 和 `startsAt` 识别同一次发生，重复投递更新记录。恢复关联同一个事件 UUID |
| Redis 超时和接口变慢几乎同时出现呢？ | 启用关联后，结合时间窗、关联标签及已登记的依赖判断能否共享调查。保留各子事件，时间接近本身无法证明根因相同 |
| 大量告警能并行吗？ | 分析 Worker 从 PostgreSQL 领取任务，默认并行度为 2。租约限制重复处理，积压时关注待处理数和最老等待时间 |
| 模型暂时不可用怎么办？ | 可配置主备供应商及本地 Ollama 降级简报。失败可重试，耗尽后保留原因。简报的证据范围和自主调查不同 |
| 已恢复是否就算查明原因？ | 恢复说明触发条件已解除。还要核对业务指标和报告，再决定是否形成复盘经验 |

### 如何使用飞书通知

飞书是可选的群告警入口。自建应用通过长连接接收授权群消息。启用前核对接收群、成员权限和待补发记录。**同一群停用后重新开启，可能补发停用期间的消息。**

通知末尾的长串字符是 **事件编号（UUID）**，串联触发、分析和恢复。需要看详情时，在群里真正 @ 机器人，复制通知中的命令。下面的尖括号连同里面的文字都要替换。

```text
argus 证据 <事件编号>
argus 复盘 <事件编号>
argus 排查 <事件编号>
```

查看和调查分别需要对应授权。群成员都可能看到回复，请勿发送密钥和原始敏感日志。需要跨轮追问、切换环境、展开报告时，可以回到工作台。[飞书配置与权限](deploy/alerting/feishu.md) · [真实触发与恢复记录](deploy/evidence/asset-uat/20261223-feishu-push/summary.md)

<a id="knowledge"></a>
## 5. 把已有资料变成可用的证据

| 要解决的问题 | 资料放在哪里 | 如何确认生效 |
| --- | --- | --- |
| 团队通用概念、共享说明 | 上传 `.txt` 或 `.md` 文件 | 保存 `taskId`，等索引任务变为 `SUCCESS` 后再问。内容跨环境共享 |
| 某个环境的排查步骤 | **知识中心** 中的托管手册 | 检查当前生效版本、服务或告警绑定，再从对应环境查询 |
| 业务错误码是什么意思 | 从指定 Git 提交导出支持格式的错误码，预览并审核导入 | 对照仓库、提交、服务和错误码，核对来源 |
| 有过类似故障吗 | 在 **告警事件** 提交经验，由同环境另一名写入用户在 **知识中心** 复核 | 核对当时根因和适用条件，用本次现场证据重新验证 |

### 检索时各组件分别做什么

例如，手册里写的是“连接池耗尽”，值班人问的是“为什么请求都在排队”。关键词检索善于定位原文中的术语，向量检索可以找意思相近的段落。拿到候选段落之后，模型才有材料组织答案。

- **BM25 关键词检索**擅长查错误码、类名和精确术语。通用资料可从 `RAG_BM25_DIR` 读取语料。环境手册的关键词索引由各应用进程根据生效版本维护，版本变化后重新构建。
- **向量检索**适合不同说法表达相近意思的情况。通用上传使用 DashScope `text-embedding-v4` 生成向量，存入 Milvus。Redis 可缓存向量化结果和会话。托管手册的可选向量增强独立配置，可选 Ollama 或 DashScope。
- **混合检索**用 RRF 合并关键词与向量两份排名。`hybrid+rerank` 可以再由重排模型筛选，默认重排模型为 `gte-rerank-v2`。聊天的混合调度和文档的混合检索是两个开关。
- **版本发布**可以让旧资料在新索引写完前继续提供查询。通用上传需显式配置 `ARGUS_UPLOAD_VERSIONS_DIR`，使用单写入实例，并把可见版本目录与 Milvus 一起备份。新建工作台示例未开启这一项。

共享上传仅凭应用 API Key 即可使用。涉及具体环境的敏感资料应先脱敏，并按访问范围选择存放位置。对外调用模型前，核对组织允许发送的数据范围。

[手册与上传版本](ARGUS-MANUALS-6.md) · [错误码支持的格式](ARGUS-ERROR-CODES-53.md) · [导出工具](deploy/export_asset_error_codes.py) · [历史经验召回与评测](deploy/ARGUS-8-INCIDENT-RECALL.md) · [历史语料的检索评测与局限](eval/检索评测最终报告.md)

<a id="install"></a>
## 6. 从零搭建一套独立工作台

已有服务的用户可以跳到[接入业务](#onboard)。本节面向一台新的 Linux 测试机，采用前后端独立发布，默认只允许本机和 SSH 转发访问。开发电脑只需浏览器和 SSH 客户端即可使用部署好的服务。

```mermaid
flowchart TB
    U["浏览器"] -->|HTTPS| N["Nginx · Vue 静态页面"]
    N -->|同源 API 和 SSE| J["Spring Boot · Argus"]
    J --> D[("PostgreSQL 16<br/>资产、告警、审核")]
    J --> R[("Redis 7<br/>会话、缓存")]
    J --> M[("Milvus<br/>共享向量")]
    J --> Q["DashScope<br/>聊天与向量化"]
    J -->|查指标| P["Prometheus"]
    J -->|查日志| L["Loki"]
    P -->|抓取| B["业务服务与中间件"]
    B -->|需配置日志采集| L
    P --> A["Alertmanager"]
    A -->|内部 Webhook| J
```

### 6.1 准备构建环境

| 位置 | 需要准备 |
| --- | --- |
| 构建机 | Git、JDK 17、Maven、Node.js 24、npm。前端浏览器测试另需 Chrome |
| 运行机 | Linux、Docker 和带 `--wait` 的 Compose 插件、Bash、Python 3、OpenSSL、curl。以下示例使用常规 rootful Docker |
| 外部依赖 | 可用的 DashScope 密钥和模型访问权限，能拉取所需镜像。实时监控还需一个允许采集的业务目标 |

下面假设构建和运行都在这台 Linux 测试机上完成。在**干净的源码副本根目录**启动 Bash，按顺序执行各段。`mvn clean` 会清空 `target/`，不要在里面保存运行配置或备份。构建机和运行机分离时，将产物、相应部署模板和校验值一起送到运行机。

```bash
set -euo pipefail
repo="$(pwd)"
git rev-parse HEAD
mvn -B clean package -Papi-only
(
  cd frontend
  npm ci --ignore-scripts
  npm run build
)
sha256sum target/argus-1.0-SNAPSHOT.jar
test -s frontend/dist/index.html
```

后端产物为 `target/argus-1.0-SNAPSHOT.jar`，前端产物为整个 `frontend/dist/`。保存提交 ID 和 JAR 摘要。下面组合三份文件，不要混入根目录的旧 `docker-compose.yml`。

| 文件 | 提供的服务 |
| --- | --- |
| [compose.yaml](deploy/alerting/compose.yaml) | app、PostgreSQL、Redis、Prometheus、Alertmanager |
| [standalone.yaml](deploy/alerting/standalone.yaml) | 单机 Milvus、Loki、持久化上传目录、容器内连接地址和健康检查 |
| [web.yaml](deploy/alerting/web.yaml) | HTTPS Nginx，默认将宿主机 `127.0.0.1:443` 转到容器 `8443` |

### 6.2 新建运行目录

使用普通用户执行，下面仅对告警令牌的属主设置使用 `sudo`。目录已存在时 `mkdir` 会停止，避免覆盖旧部署。确认端口 443、9900、9090 未被占用，且当前 Docker 主机没有同名 Compose 项目。

```bash
run="$HOME/argus-lab"
mkdir -m 700 "$run"
cd "$run"
mkdir web
cp "$repo"/deploy/alerting/{compose.yaml,standalone.yaml,web.yaml,embedEtcd.yaml} .
cp "$repo"/deploy/alerting/{alertmanager.yml,prometheus.yml,rules.yml} .
cp "$repo"/deploy/alerting/web/{nginx.conf,publish.py} web/
cp "$repo/target/argus-1.0-SNAPSHOT.jar" app.jar
chmod 644 ./*.yml ./*.yaml web/nginx.conf
python3 web/publish.py --dist "$repo/frontend/dist"
```

最后一条命令校验静态文件，输出前端发布摘要。记下它，后续可按版本回退。保留 `web/releases/` 和 `web/site/` 中的历史资源。

<a id="credentials"></a>
### 6.3 生成登录凭据和服务配置

在同一 Bash 窗口中执行。以下脚本会提示输入一次供应商密钥，自动生成独立的应用密钥、数据库密码、Redis 密码、告警令牌和两个资产账号令牌。请关闭命令跟踪，避免记录输入和变量。文件只保存在仓库外的运行目录。

```bash
set +x
umask 077
read -rsp 'DashScope API Key: ' dash_key
printf '\n'
[[ "$dash_key" =~ ^[A-Za-z0-9._-]+$ ]] || { echo '请核对密钥字符'; exit 1; }
pg_pass="$(openssl rand -hex 32)"
hook="$(openssl rand -hex 32)"
printf 'COMPOSE_FILE=compose.yaml:standalone.yaml:web.yaml\nARGUS_SESSION_REDIS_PASSWORD=%s\n' \
  "$(openssl rand -hex 32)" > .env
printf 'POSTGRES_USER=argus\nPOSTGRES_DB=argus\nPOSTGRES_PASSWORD=%s\n' "$pg_pass" > db.env
printf '%s' "$hook" > token
sudo chown 65534:65534 token
cat > app.env <<EOF
DASHSCOPE_API_KEY=$dash_key
APP_API_KEY=$(openssl rand -hex 32)
SPRING_AI_MCP_CLIENT_ENABLED=false
MCP_TENCENT_CLS_SSE_ENDPOINT=/disabled
ALERTING_ENABLED=true
ALERT_DATABASE_USERNAME=argus
ALERT_DATABASE_PASSWORD=$pg_pass
ALERT_WEBHOOK_TOKEN=$hook
ALERT_ANALYSIS_ENABLED=false
FEISHU_ENABLED=false
ARGUS_CHAT_MODEL_INTENT=true
ARGUS_CHAT_HYBRID=true
ARGUS_OBSERVABILITY_REQUEST_EVIDENCE=true
SPRING_APPLICATION_JSON={"argus":{"assets":{"users":{"reader":{"token":"$(openssl rand -hex 32)","environments":["lab"],"writer":false,"investigate":true},"editor":{"token":"$(openssl rand -hex 32)","environments":["lab"],"writer":true,"investigate":false}}}}}
EOF
unset dash_key pg_pass hook
chmod 600 .env db.env app.env
```

使用受限编辑器在服务器查看 `app.env`。`APP_API_KEY` 对应第一个输入框，`SPRING_APPLICATION_JSON` 中 `reader` 或 `editor` 对应第二个，所选用户的 `token` 对应第三个。只向每位使用者交付其获准使用的凭据，别把整个文件发出去。

- `editor` 用来录入示例资产，`reader` 可读资产并调查现场。示例未设管理员。要试双人审批，另配一个同环境的独立写账号。
- `ALERTING_ENABLED=true` 启用依赖 PostgreSQL 的资产和事件模块，启动时执行包内建表脚本。示例关闭自动分析和飞书推送，仍可在工作台主动提问。
- `.env` 供 Compose 读取，`app.env` 注入应用，`db.env` 初始化 PostgreSQL。`token` 供 Alertmanager 的 UID 65534 读取，内容与 `ALERT_WEBHOOK_TOKEN` 必须一致。首次落库后单改 `db.env` 不会重置库内口令。

### 6.4 对齐环境和采集目标

模板以秒杀应用的 `/actuator/prometheus` 为例。没有业务目标时，按回车即可先用空目标列表启动。要接入业务，填入 **Prometheus 容器可达** 的主机名或 IPv4 和端口，例如 `orders.internal:8080`。请仅使用获准采集的地址。

```bash
read -rp '业务指标目标 host:port，暂不接入可留空: ' target
if [[ -z "$target" ]]; then
  sed -i "s/\['SERVICE_HOST:8080'\]/[]/" prometheus.yml
elif [[ "$target" =~ ^[a-zA-Z0-9._-]+:[0-9]+$ ]]; then
  sed -i "s/SERVICE_HOST:8080/$target/" prometheus.yml
else
  echo '请检查主机名和端口'
  exit 1
fi
sed -i 's/argus_env: verified-51/argus_env: lab/g' prometheus.yml
sed -i 's/environment: standalone/environment: lab/g' rules.yml
chmod 644 prometheus.yml rules.yml
```

示例保留 `job=seckill` 和 `instance=seckill-01`，方便与下一节的部署绑定对应。若改成自己的名称，同时检查指标路径、查询规则和资产标签。Loki 启动后还需要日志采集器把业务日志送进去。

### 6.5 发布到本机 HTTPS

下面生成仅用于回环访问的测试证书。正式使用时应换成与实际域名匹配的受信任证书。

```bash
install -d -m 700 web/tls
openssl req -x509 -newkey rsa:3072 -sha256 -days 180 -nodes -subj /CN=localhost \
  -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' \
  -addext 'basicConstraints=critical,CA:FALSE' -addext 'extendedKeyUsage=serverAuth' \
  -keyout web/tls/privkey.pem -out web/tls/fullchain.pem
openssl x509 -in web/tls/fullchain.pem -noout -dates -fingerprint -sha256
docker compose config --quiet
docker compose up -d --wait
docker compose ps
docker compose exec -T web nginx -t
curl -fsS --cacert web/tls/fullchain.pem https://127.0.0.1/actuator/health
curl -fsS http://127.0.0.1:9090/-/ready
```

检查容器健康状态和响应中的 `"status":"UP"`。然后按[第一节](#connect)建立 SSH 转发，用 `editor` 登录。应用健康、模型可用、目标有数据需要分开验证，空环境中资产列表为空是预期结果。

<details>
<summary>已有实例如何更新或回退</summary>

1. 记录现有 Git 提交、镜像、JAR SHA-256、前端摘要和 Compose 文件组合。备份数据库、应用配置和有关持久卷。先确认待处理的调查和审批。
2. 更新前端时在运行目录执行 `python3 web/publish.py --dist /path/to/dist`。回退使用 `python3 web/publish.py --rollback "$PREVIOUS_WEB_SHA256"`。
3. 更新后端时备份并替换 `app.jar`，再执行 `docker compose config --quiet` 和 `docker compose up -d --no-deps --force-recreate app`。环境文件变动也要重建容器。用 `docker compose exec -T app sha256sum /app.jar` 对比构建摘要。
4. 若只需暂时关闭混合调度，先等选择卡片完成或过期，再将 `ARGUS_CHAT_HYBRID=false` 写入 `app.env` 并重建 app。回退整版前确认旧代码能理解已有数据。
5. 特别注意旧版 5.1 不理解 `DEPENDENCY` 类型，旧工作台版本也可能不执行动态权限和双人审核。恢复整个数据库会覆盖备份后的写入。参阅[资产兼容性](ARGUS-ASSETS-52.md)、[工作台授权与回退](frontend/README.md)和[前端发布步骤](deploy/alerting/web/README.md)。

</details>

<a id="onboard"></a>
## 7. 让 Argus 认识第一个业务服务

**登记、采集、授权**分别解决三个问题。登记告诉 Argus 服务在哪里，采集让现场有可查数据，授权规定模型可以读取哪些数据。即使暂时没有业务目标，也可以先完成登记和部署查询。

### 7.1 登记最小资产集

使用 `editor` 登录并选择 `lab`。在 **资产中心 → 新增** 按下表逐项创建，勾选 **启用**。新建部署时，从 **所属服务** 和 **主机** 选择已保存的对象，在 Prometheus 的两个输入框分别填写 job 和 instance。没有日志源时把 Loki 留空。也可以直接使用表格下方的 API 脚本，两种方式选一种即可。

| 先后 | 类型 | ID | 名称与关联 |
| --- | --- | --- | --- |
| 1 | `HOST` | `host-a` | 主机名 `HOST_SERVICE` |
| 2 | `SERVICE` | `seckill` | 名称 `seckill`，别名“秒杀系统” |
| 3 | `DEPLOYMENT` | `deployment-seckill-01` | 关联 `host-a` 和 `seckill`，指标标签为 `seckill / seckill-01` |

<details>
<summary>用命令行代替界面录入这三条资产</summary>

先在运行机执行[第 8 节的认证函数](#api)，选择 `editor`。下面三次写入仅适用于尚未登记这些 ID 的测试环境，按顺序执行。每次成功会返回对应的版本号。

```bash
argus_request -X PUT "$base/api/assets?env=lab&expected=0" \
  --data '{"id":"host-a","kind":"HOST","name":"HOST_SERVICE","active":true}'
argus_request -X PUT "$base/api/assets?env=lab&expected=0" \
  --data '{"id":"seckill","kind":"SERVICE","name":"seckill","aliases":["秒杀系统"],"active":true}'
argus_request -X PUT "$base/api/assets?env=lab&expected=0" \
  --data '{"id":"deployment-seckill-01","kind":"DEPLOYMENT","name":"秒杀系统主实例","active":true,"host":"host-a","service":"seckill","prometheus":{"job":"seckill","instance":"seckill-01"}}'
argus_request -G "$base/api/assets/resolve" --data-urlencode 'env=lab' --data-urlencode 'name=秒杀系统'
```

`expected=0` 表示创建。修改已有资产时，先读取当前 `revision`，将它作为 `expected`，并提交完整对象。遇到 `409` 时重新加载，再核对别人已经做过的修改。

</details>

切换到 `reader`，问 **“秒杀系统部署在哪？”**。预期查到 `HOST_SERVICE`。如果只想验证资产查询，这一步已经足够。

### 7.2 让工作台能查本次部署的指标

内置[指标目录](src/main/resources/metric-catalog.json)绑定了验收环境的服务和部署。新建的 `lab` 需要自己的授权配置。下面的独立示例只授权上一步的秒杀应用，关闭日志与下游调查。在 `$HOME/argus-lab` 中执行。**外部目录会替换整个内置目录**，已有实例请在原有配置中合并并审核。

```bash
cd "$HOME/argus-lab"
cat > metric-catalog.json <<'JSON'
{
  "profiles": {},
  "bindings": [],
  "policies": [{
    "source": {
      "profile": "application", "environment": "lab", "service": "seckill",
      "deployment": "deployment-seckill-01", "job": "seckill", "instance": "seckill-01"
    },
    "logs": false, "legacyStream": false, "dependencies": []
  }]
}
JSON
cat > metrics.yaml <<'YAML'
services:
  app:
    environment:
      ARGUS_METRICS_CATALOG: file:/etc/argus/metric-catalog.json
    volumes:
      - ./metric-catalog.json:/etc/argus/metric-catalog.json:ro
YAML
chmod 644 metric-catalog.json metrics.yaml
sed -i 's/^COMPOSE_FILE=compose.yaml:standalone.yaml:web.yaml$/&:metrics.yaml/' .env
docker compose config --quiet
docker compose up -d --no-deps --force-recreate --wait app
curl -fsSG http://127.0.0.1:9090/api/v1/query \
  --data-urlencode 'query=up{job="seckill",instance="seckill-01",argus_env="lab"}'
```

检查 Prometheus 返回的 `data.result`。空数组表示没有匹配样本，值为 `0` 表示抓取失败，`1` 表示抓取成功。等待登记后出现新样本，再问 **“秒杀系统最近五分钟监控能抓到吗？”**。当前部署版本生效之前的样本可能被排除。

这里利用了 `application` 与 `job=seckill` 的内置支持，默认允许的应用实例为 `seckill-01`。改名时要核对 `ARGUS_METRICS_INSTANCES`、指标模板与授权目录。新类型的服务应按实际采集指标建立自己的 profile。

### 7.3 从一台应用扩展到多个依赖

1. 为 Redis、MySQL 和 RabbitMQ 分别登记服务、主机与部署。一个主机可复用。为每个下游建立一条从调用方指向被调用方的 `DEPENDENCY`，`service` 与 `targetService` 都填服务 ID。
2. 为每项中间件接入 exporter 或采集器。检查 `environment`、`service`、`job`、`instance` 能否唯一确定一条指标序列。需要多分区汇总时先通过记录规则聚合。
3. 为下游添加指标定义和部署绑定。需要自动跨服务取证时，再为源部署授权明确的下游指标。当前依赖授权只覆盖直接下游，登记依赖不会自动放开所有查询。
4. 若要查日志，在部署上绑定 Loki 的 `job`、`instance`、`serviceName`，核对日志流中的 `environment` 和 `service_name`，再配置允许的日志范围。
5. 先逐个问每个下游的状态。确认单项都有样本后，再试首图中的复合问题。要看到三条下游状态证据，必须真的接入三个目标。

[资产模型](ARGUS-ASSETS.md) · [批量预览、审核与历史恢复](ARGUS-ASSETS-52.md) · [跨主机采集示例](deploy/alerting/monitor/README.md) · [指标目录与依赖授权](deploy/alerting/monitor/metric-catalog.md)

<a id="api"></a>
## 8. 用 API 接入其他客户端

以下示例使用 Bash 和支持从标准输入读取请求头的 curl，在前文的 Linux 运行机上执行。通过本机 Nginx 访问。远程客户端使用管理员提供的 HTTPS 地址与受信任证书。请勿把真实令牌硬编码到脚本中。

### 8.1 认证和环境

```bash
cd "$HOME/argus-lab"
set +x
base=https://127.0.0.1
read -rsp 'APP_API_KEY: ' app_key
printf '\n'
read -rp '资产账号（reader 或 editor）: ' actor
read -rsp '资产令牌: ' asset_token
printf '\n'
argus_request() {
  printf '%s\n' "X-API-Key: $app_key" "X-Asset-User: $actor" \
    "X-Asset-Token: $asset_token" 'X-Asset-Environment: lab' \
    'Content-Type: application/json' |
    curl -fsS --cacert web/tls/fullchain.pem -H @- "$@"
}
argus_request "$base/api/assets/profile"
argus_request "$base/api/assets?env=lab"
```

`profile` 应返回 `environments`、`writer`、`investigate`、`admin`、`model`。写资产前用 `editor`，查状态前重新执行此段切到 `reader`。如果请求头指定了环境，查询参数 `env` 要与它一致。函数用于 JSON 请求，上传文件应改用 multipart。

### 8.2 普通聊天和流式追问

三个 ID 经常同时出现。**会话 ID** 跟随连续对话，**请求 ID** 每次重新生成，**事件 UUID** 标识一条告警的整个生命周期。

```bash
session="$(openssl rand -hex 16)"
trace="$(openssl rand -hex 16)"
argus_request "$base/api/chat" -H "X-Trace-Id: $trace" \
  --data "{\"id\":\"$session\",\"question\":\"秒杀系统部署在哪？\",\"hybrid\":true,\"includeSteps\":true}"
printf '\n请求 ID %s\n' "$trace"
```

普通响应读取 `data.answer`。混合任务可附带 `data.report`，其中 `facts` 是证据列表，`sources` 是从 1 开始的引用编号。`data.steps` 记录当前请求的已采集调用。存在 `data.ask` 时先等待用户选择。

```bash
stream_trace="$(openssl rand -hex 16)"
argus_request -N "$base/api/chat_stream" -H "X-Trace-Id: $stream_trace" \
  --data "{\"id\":\"$session\",\"question\":\"它最近五分钟的状态怎么样？\",\"hybrid\":true,\"includeSteps\":true}"
printf '\n流式请求 ID %s\n' "$stream_trace"
```

`-N` 让 curl 收到事件就输出。混合分支会先校验答案，再发完整 `content`、`report`、可选的 `ask` 或 `task`、`steps` 和 `done`。前端应等待结束事件。普通聊天、SSE 可以在同一会话交替使用。

<details>
<summary>如何提交用户选择和恢复调查</summary>

沿用当前账号、环境和会话 `id`，为请求分配新的 `X-Trace-Id`。把返回卡片的 `taskId`、`questionId`、`revision`、`environment` 原样带入 `reply`。选择时传选项的 `id`，显示文本只用于界面。下面是结构示例，编号必须替换成尚未核销的真实卡片值。

```json
{
  "id": "example-session",
  "question": "继续检查选中的部署",
  "hybrid": true,
  "includeSteps": true,
  "reply": {
    "taskId": "00000000-0000-4000-8000-000000000001",
    "questionId": "00000000-0000-4000-8000-000000000002",
    "revision": 1,
    "environment": "lab",
    "action": "select",
    "value": "replace-with-option-id"
  }
}
```

`select` 选择，`supplement` 手动补充，`unsure` 表示不确定，`cancel` 取消。不要重放过期的卡片，也不要在日志里保存卡片凭据。[前端选择组件](frontend/InvestigationAsk.vue)

</details>

### 8.3 常用接口速查

| 方法与路径 | 作用和使用条件 |
| --- | --- |
| `GET /actuator/health` | 检查应用健康，不验证模型质量或业务可用性 |
| `GET /api/assets/profile` | 查看当前账号的环境与能力 |
| `GET /api/assets/resolve?env=lab&name=seckill` | 按名称或别名解析部署，可附 UTC 时间 `at` |
| `GET /api/assets/dependencies?env=lab&service=seckill` | 按稳定服务 ID 查直接依赖 |
| `PUT /api/assets?env=lab&expected=0` | 创建资产，更新需当前版本号和完整对象 |
| `POST /api/chat`、`POST /api/chat_stream` | 普通聊天与 SSE，`id` 最长 64 字符，`question` 最长 4,096 字符 |
| `POST /api/ai_ops/investigate` | 按授权的环境和服务或事件 ID 发起调查，例如 `{"environment":"lab","service":"seckill","minutes":5}` |
| `GET /api/workspace/events?env=lab` | 列出授权环境的近期告警 |
| `GET /api/workspace/events/{id}?env=lab` | 查询事件报告和取证过程 |
| `GET /api/manuals/search?env=lab&query=Redis` | 检索已授权手册。管理列表 `GET /api/manuals?env=lab` 需写权限 |
| `POST /api/upload` | multipart 表单字段 `file`，共享资料上传 |
| `GET /api/index/tasks/{taskId}` | 根据上传返回的任务 ID 查索引进度 |
| `POST /api/alerts` | 仅供内部 Alertmanager 使用独立 Bearer 令牌，工作台 Nginx 对这个路径返回 404 |

### 8.4 用请求 ID 核查真实调用

在同一运行目录检索刚才两次请求。下面只筛选请求终态，避免把整份应用日志复制到聊天或工单里。

```bash
for rid in "$trace" "$stream_trace"; do
  docker compose logs --no-color app | grep -F "argus_request_evidence trace_id=$rid "
done
unset app_key asset_token actor
```

每个请求应能找到唯一终态。核对 `http_status`、`outcome`、`async_worker` 和 `model / planner / executor / prometheus / loki` 五项计数。HTTP 200 也可能表示等待用户、按策略拒绝或证据不全，需要一起看业务答复。没有采集记录时，不能直接把缺失的调用数记为零。

<a id="check"></a>
## 9. 验证、配置和排障

### 首次上线前逐项检查

| 检查项 | 如何验证 | 通过标准 |
| --- | --- | --- |
| 页面与 API | 打开 HTTPS 首页和 `/actuator/health` | 页面、静态资源正常加载，健康状态为 UP |
| 身份隔离 | 不带 API Key 访问 `/api/assets/profile`，再使用两种账号 | 未认证请求被拒绝，写入和调查能力与配置一致 |
| 部署查询 | 用 `reader` 查询秒杀系统部署 | 主机与登记一致，能展开证据 |
| 现场取证 | 先看 Prometheus 样本，再用 SSE 查询近期状态 | 有相应的调用计数、明确的时间范围和结束事件 |
| 安全边界 | 用无调查权账号查询运行状态 | 不发生越权的指标和日志读取 |
| 缺少目标 | 在多个授权目标下请求检查服务状态 | 需要选择时出现卡片，选择后继续，重复提交被拒绝 |
| 告警闭环 | 在独立测试环境核对触发、分析与恢复 | 恢复复用原事件编号，调查证据可追溯，确认通知范围 |

### 常用配置对照

下表的默认值来自应用配置。Compose 覆盖文件和本指南的示例会覆盖其中一部分。修改后重建对应的容器。完整配置见 [application.yml](src/main/resources/application.yml)。

| 配置 | 默认或示例 | 用途 |
| --- | --- | --- |
| `ARGUS_CHAT_MODEL_INTENT` / `ARGUS_CHAT_HYBRID` | `false` / `true` | 工作台完整混合调度时两者均开启 |
| `ARGUS_OBSERVABILITY_REQUEST_EVIDENCE` | `false` | 启用请求级计数。配合 `LOGGING_PATTERN_LEVEL=%5p` 保持终态单行输出 |
| `ALERTING_ENABLED` / `ALERT_ANALYSIS_ENABLED` | `false` / `false` | 资产与事件模块、自动分析分别启用 |
| `ALERT_ANALYSIS_PARALLELISM` / `ALERT_ANALYSIS_MAX_ATTEMPTS` | `2` / `3` | 分析并行度、尝试次数上限 |
| `ALERT_ANALYSIS_CORRELATION` | `false` | 开启相关告警收集。默认收集 5 秒，关联窗口 90 秒 |
| `ALERT_ANALYSIS_INCIDENT_RECALL` | `false` | 允许调查参考符合条件的历史经验 |
| `FEISHU_ENABLED` | `false` | 启用前核实群和补发范围 |
| `RAG_RETRIEVAL_MODE` | `vector` | 可选 `bm25`、`hybrid`、`hybrid+rerank` |
| `ARGUS_MANUAL_VECTOR_ENVIRONMENTS` | 空 | 选择启用手册向量增强的环境，还需设置供应商、模型、版本和维度 |
| `ARGUS_PUBLIC_DOCS_ONLINE` / `ARGUS_PUBLIC_DOCS_SEARCH` | `false` / `false` | 区分官方资料在线访问和受限的公开资料搜索 |
| `SESSION_STORE` | `redis` | 服务端会话，默认 TTL 为 24 小时 |

**聊天模型**使用 DashScope 的通义千问（Qwen）系列。标准和精确模式在[聊天模型配置](src/main/java/org/example/config/ChatModelConfig.java)中使用 SDK 的默认模型名，分别配置温度和输出长度。要确认某次调用的实际型号，应核对运行版本与供应商记录。

**告警模型切换**还要在服务端配置 `alerting.analysis.failover` 及相应的主备地址、模型和凭据。设置页选择后续调查或报告使用的供应商，普通聊天和向量化保持各自配置。参见[供应商与权限管理](frontend/README.md)。

### 遇到问题先看哪里

| 现象 | 先检查 | 再处理 |
| --- | --- | --- |
| 开放了 443，外部仍连不上 | 在服务器执行 `docker compose port web 8443` | 若只显示回环地址，使用 SSH 转发。定向直连还需配置监听地址、安全组、Nginx 白名单和证书 |
| 页面打开后提示 401 或 403 | 区分是 Nginx 拒绝整个站点，还是某个 API 拒绝请求 | 前者核对来源 IP，后者核对应用密钥、资产令牌、环境和具体授权 |
| 返回 502 或无法启动 | `docker compose ps` 和 `docker compose logs --tail 80 app` | 核对 app.jar、容器依赖、数据库口令、模型密钥和 MCP 配置。日志对外分享前脱敏 |
| 能提问，资产页却为空 | 查 `/api/assets/profile` 和当前选中的环境 | 核对 `ALERTING_ENABLED`、账号授权和资产是否生效 |
| 只返回一串部署标签 | 检查请求体中的 `hybrid` 和服务端两项聊天开关 | 确认浏览器使用新的静态资源，核对模型计数和报告 |
| 现场查询被拒或返回无样本 | 分别核对授权目录、资产绑定和 Prometheus 实际标签 | 消除重复映射，检查当前版本生效时间、抓取窗口和采集器 |
| 看不到日志证据 | 检查日志有没有写入 Loki、是否绑定对应服务和环境 | 核对日志策略与授权。缺少日志时应保留结论限制 |
| SSE 等一会儿才输出整段 | 先检查是否进入混合分支 | 校验后整段输出是正常行为。若一直无结束事件，检查代理缓冲、连接超时及终态 |
| 同一请求出现两条终态 | 核对日志格式以及客户端是否重用了请求 ID | 设置 `LOGGING_PATTERN_LEVEL=%5p`，重建 app，使用新 ID 分别复验普通和 SSE |
| 上传成功，问不到新内容 | 查索引任务状态、查询模式、资料范围 | 等待 `SUCCESS`，确认查询使用对应的集合、版本和语料目录 |
| 告警长时间没有报告 | 检查是否打开自动分析、队列积压、重试和失败原因 | 查看独立监控和供应商可用性，避免只依赖 Argus 自己报告故障 |

### 开发和自动化验证

本地修改 UI 时，在 `frontend/` 执行以下命令。Vite 将 API 代理到开发机的 `localhost:9900`。浏览器测试使用替代 API，运行时需要 Chrome。

```bash
npm ci --ignore-scripts
npm run build
npm test
npm run dev
```

独立发布直接使用 `dist/`。只有兼容旧的前后端合包时才需要 `npm run sync`。[前端开发说明](frontend/README.md)

在干净的源码副本根目录执行后端检查。部分 PostgreSQL、模型与检索集成用例需要专门的隔离测试配置，查看测试报告中的跳过项。

```bash
bash scripts/ci.sh
```

[CI 脚本](scripts/ci.sh)包含 Maven verify、JaCoCo 门禁、部分密钥和输出语句检查。要快速复查已保存的混合调度结果，只需运行下面的离线校验，无需模型密钥或启动服务。

```bash
python3 deploy/evidence/asset-uat/20261223-hybrid/verify.py
```

成功时应显示 `PASS 28 API requests, 20 model summaries, 33 terminal records`。该脚本检查已保存的结果。验证新部署时还应执行上面的在线检查，使用真实浏览器可参考 [Playwright 验收脚本](deploy/verify_workspace_live.cjs)。

### 这些能力是怎样验证的

| 可复查的验收记录 | 验证范围 |
| --- | --- |
| [工作台混合调度 · 2026-12-23](deploy/evidence/asset-uat/20261223-hybrid/summary.md) | 28 次 API 和 5 次浏览器聊天请求，33 条唯一终态，20 个带工具证据的模型归纳。独立 PostgreSQL 16 回归共 265 项，259 通过、6 跳过 |
| [前后端独立发布](deploy/evidence/asset-uat/20261223-web-split/summary.md) | HTTPS、静态资源、代理与客户端 |
| [飞书告警推送](deploy/evidence/asset-uat/20261223-feishu-push/summary.md) | 真实通知、分析和恢复链路 |
| [告警重试与并行](deploy/evidence/asset-uat/20261222-alert-reliability/summary.md) | 去重、关联、降级、重试与耗尽，报告区分了真实调用与合成输入 |
| [资产指标目录](deploy/evidence/asset-uat/20261222-catalog/summary.md) | Redis、MySQL、RabbitMQ 的指标选择、采样和范围校验 |
| [独立 Compose](deploy/evidence/asset-uat/20261221-compose/summary.md) | 容器依赖、会话、向量检索、指标和日志链路 |

这些记录对应各自报告中的提交与测试环境。延迟、模型用量和识别结果会随模型、资产规模和现场数据变化。查具体版本时，以对应报告里的 Git 提交和构建摘要为准。

<a id="code"></a>
## 10. 从哪里继续读源码

| 想了解什么 | 建议的阅读顺序 |
| --- | --- |
| 项目目标和开发进度 | [蓝图](ARGUS-BLUEPRINT.md) → [主计划](ARGUS-PLAN.md) → [第十阶段设计](deploy/ARGUS-10-HYBRID.md) |
| 一个问题怎样变成证据 | [聊天界面](frontend/Chat.vue) → [请求处理](src/main/java/org/example/controller/ChatController.java) → [混合调度](src/main/java/org/example/controller/HybridChat.java) → [调查工具](src/main/java/org/example/agent/tool/) |
| 为什么这个人能查这台机器 | [资产授权](src/main/java/org/example/asset/AssetApi.java) → [资产版本](src/main/java/org/example/asset/Assets.java) → [指标目录校验](src/main/java/org/example/agent/tool/AssetMetricCatalog.java) |
| 告警如何去重和恢复 | [Webhook 处理](src/main/java/org/example/alert/AlertmanagerWebhookService.java) → [事件和任务代码](src/main/java/org/example/alert/) → [数据库脚本](src/main/resources/db/) |
| 如何追踪一次异步请求 | [TraceIdFilter](src/main/java/org/example/common/TraceIdFilter.java) → [RequestEvidence](src/main/java/org/example/common/RequestEvidence.java) |
| 如何修改页面和发布 | [Vue 工作台](frontend/) → [Nginx 配置](deploy/alerting/web/nginx.conf) → [发布程序](deploy/alerting/web/publish.py) |
| 如何补回归或评估检索 | [测试源码](src/test/java/org/example/) · [检索实验](eval/retrieval-sweep/) · [CI 工作流](.github/workflows/ci.yml) |

早期阶段文档保留了当时的接口和验收条件。阅读时请留意版本，当前工作台以本指南链接的源码、配置和对应阶段报告为准。

本项目采用 [Apache License 2.0](LICENSE)。

[回到连接指南](#connect) · [查看部署步骤](#install) · [查找常用接口](#api)
