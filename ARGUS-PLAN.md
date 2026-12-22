# Argus 运维助手阶段计划

[目标蓝图](ARGUS-BLUEPRINT.md) · [代码现状与演练依据](ARGUS-STATUS.md) · [新窗口交接](ARGUS-HANDOFF.md) · [2026-12-20 蓝图与发布审计](ARGUS-RELEASE-AUDIT.md)

2026-12-22 压测机 AGENT_IP 的 /opt/argus 是可替换的常驻测试环境。已部署 9a2906e 第二次完整构建，运行包 SHA-256 为 `f96e8920e0aa172c9a5f7a9f6bc717788a01b0f022cc0044b6475c6db6ce746e`。[常驻升级和同包隔离复验](deploy/evidence/asset-uat/20261222-155239/summary.md)通过，飞书关闭。下一步补告警重试与积压观测。

## 执行顺序与验收口径

| 阶段 | 当前进展 | 下一项验收 |
|---|---|---|
| 1 告警 | 主链路已演练，已恢复事件的过期租约修复并通过 [租约回归](deploy/evidence/asset-uat/20261220-alert-lease/summary.md) | [PostgreSQL 16 复验](deploy/evidence/asset-uat/20261221-pg16/summary.md)已通过 HTTP 并发与实际 Worker 重启，待补模型失败重试与积压观测 |
| 2 调查 | 真实取证和模拟告警回放均有记录 | 当前调度下验证 Alloy 应用异常栈、业务请求关联和检索降级 |
| 3 记忆 | 已有复盘、报告引用、隔离双事件和异根因对照 | 真实业务案例的人工确认及冲突呈现 |
| 4 飞书 | 已有通知和命令，阶段 8 已隔离验证本地收件 | 当前候选的外部送达、中断补发及状态回查 |
| 5 资产、版本与错误码 | 5.1 定向遗留验收关闭。5.2 隔离功能 12 项通过，尚未正式发布。5.3 查码及管理页通过本地 Chrome 验收 | 正式版本绑定等待可信产物记录 |
| 6 知识 | 手册版本管理、Git 导入、告警回放、向量与混合检索已通过隔离验证。回填和双实例一致性已复验，压测机已完成中文模型对照 | 百炼限定主题搜索已通过隔离验证，多主题检索和正文基线已验证，通用上传、容器替换续跑和隐藏分片回收已通过隔离验证。阶段 6 联合验收 23 项通过。正式启用中文向量前需扩大评测 |
| 7 入口 | 统一任务及请求关联已通过隔离验收，Tasklist 3/3，Checklist 2/2，现场范围仅抓取状态 | 联验获准的跨入口深度调查、历史部署与经验召回 |
| 8 经验 | 真实模型、向量及 BM25 双事件隔离闭环通过，Tasklist 3/3，Checklist 1/2 | [闭环报告](deploy/evidence/asset-uat/20261220-incident-loop/summary.md)。尚待真实业务信号、人工确认和外部通知验收，召回默认关闭 |

旧阶段未完成项继续保留。触及对应路径时补回归并记录版本、执行环境、事件或测试编号、结果与限制。只有实际验证通过才勾选，模拟回放、真实演练、线上部署分别标注。

## 当前范围与下一步

2026-12-20 审计后的执行顺序如下。历史验收保留各自范围和构建摘要。

1. 已修复告警 Worker 缺失时，恢复事件的过期任务可能一直处于 `running` 的问题。本地独立 PostgreSQL 通过 7 项，见[租约回归](deploy/evidence/asset-uat/20261220-alert-lease/summary.md)。2026-12-21 已通过[PostgreSQL 16 复验](deploy/evidence/asset-uat/20261221-pg16/summary.md)，包括 7 项仓储回归和真实进程重启。
2. 2026-12-21 `mvn clean verify` 已通过，`service` 71.09%，`agent.tool` 73.49%，门槛保持 70%。隔离空库、5.1 升级、重复启动及升级前后备份恢复通过。写入生效依赖后只换回 5.1 仍会造成资产查询 HTTP 500。随后在压测机独立 Compose 栈完成 [Milvus、Redis、Prometheus、Loki 和告警链路验收](deploy/evidence/asset-uat/20261221-compose/summary.md)，无宿主端口发布，应用重建后会话、向量和告警状态均保留。正式部署未改动。已在固定提交 `9a2906e4745b1a757e8aac12df59fb8f046bbe4a` 上完成独立 worktree 构建，JAR SHA-256 为 `19840e10f638fdae62b0e2881ea99bee1e7e84df63474bec71f48b5cf129fdbc`，源码清单见 [发布候选固化复验](deploy/evidence/asset-uat/20261222-release-candidate/summary.md)。Maven verify 通过，正式部署未改动。候选日志采用 `logging.pattern.level=%5p` 或经复验的等效单行格式，检查每个请求 ID 仅一条终态。
3. 联通跨入口深度调查、历史时点资产和经验复用，用同一候选回归全入口权限及知识生命周期。真实业务信号、人工确认和外部通知留待获准的隔离演练。

原四阶段覆盖告警接收、自主查证、复盘记忆和飞书交互。自动调查已通过部分真实演练，未勾选项仍待验收。普通对话、手动分析、飞书命令和 Webhook 已共用只读部署调查，咨询、资产和复盘等意图已纳入统一任务。下面新增第五至第八阶段，原四阶段及历史记录保留在后文。

2026-12-17 清理了旧评测语料。运行手册原文在 [deploy/runbooks](deploy/runbooks)，已部署实例的 Milvus 集合是 argus_runbooks_17。biz 中来源为 aiops-docs/ 的 22,227 条向量删除后复查为零。原始评测资料可从清理前的 Git 版本恢复；评测脚本、历史结果及金标仅供离线实验。重跑时在本地准备 aiops-docs/，设置 ARGUS_RUN_EVAL=true，使用 argus_eval 集合。评测报告不代表新语料效果。

### 第五阶段 · 资产、业务错误码与 Git 同步

**目标**　用户按名称就能查询获准访问的服务、环境、实例、依赖、版本和错误码来源。

#### 5.1 当前迭代 · 从服务名到可查询实例

**目标**　输入“秒杀系统部署在哪”，返回有权查看的环境、部署、主机和观测绑定，查询过程不访问业务日志或执行诊断。

**Tasklist**

- [x] 核对数据库初始化和升级方式、鉴权、现有实例范围校验及 Prometheus、Loki 标签。记录可复用代码和真实映射来源。
- [x] 增量建立主机、服务、别名、部署实例、观测绑定，支持环境、有效期和稳定 ID。验证空库初始化及已有事件库升级。
- [x] 提供最小管理 API，覆盖录入、查询、修改、停用和恢复，记录操作人及变更前后值。只读解析工具复用同一查询服务。
- [x] 用核实过的秒杀部署登记样例。测试夹具隔离，记录脱敏调用轨迹及回滚方法。见 [双机登记](deploy/evidence/asset-uat/20261218-144428/summary.md)、[定向复验](deploy/evidence/asset-uat/20261218-175019/summary.md)和[部署及回滚记录](deploy/evidence/asset-uat/20261218-session-rollout.md)。

**Checklist**

- [x] 名称和别名返回相同部署，标签与已有采集配置一致。无绑定时说明缺口，禁止退回全局查询。
- [x] 覆盖一机多服务、多副本、跨环境重名、未知对象和越权。歧义时不擅自选择，越权不泄露候选。
- [x] 停用后当前查询排除旧部署，历史时间仍可定位，恢复后无重复。原有告警调查回归通过。

#### 5.2 至 5.3 后续拆分

5.2 的依赖查询、管理页浏览器流程、候选审批和迁移历史等已纳入 [联合隔离验收](deploy/evidence/asset-uat/20261218-163443/summary.md)，12 项通过，另有 2 项超出本轮范围。尚未正式发布。定时采集和后续发布验收单独跟踪。5.1 的 E2E-05 和 REG-03 已在独立实例复验通过，见[定向复验报告](deploy/evidence/asset-uat/20261218-175019/summary.md)。

5.2 复用 5.1 的稳定 ID 增加依赖边、候选导入审核和管理页面，验收跨机中间件与迁移历史。5.3 按部署版本关联授权 Git 仓库，完成错误码同步、精确查询、冲突处理与回滚。以下清单覆盖整个第五阶段。

5.3 已实现按固定 Git 提交导出 Java 错误码、按部署修订人工导入、精确及历史查询。本地真实秒杀仓库的 40400 已通过隔离 HTTP 验证，见 [5.3 操作说明](ARGUS-ERROR-CODES-53.md)和[查询证据](deploy/evidence/asset-uat/20261218-error-code/source-lookup.json)。请求级只读查码工具、同步审核及撤回 API 已通过隔离验证。管理页已通过本地 Chrome 验收，可信正式提交映射和远端 Git 同步仍待推进。

#### Tasklist
- [x] 将版本化错误码查询封装成请求级只读工具 `lookupErrorCode`。隔离 PostgreSQL 用例 CODE-03 通过。
- [x] 将只读查码工具接入普通聊天和 SSE，验证部署歧义、越权、缺词典以及现场调用为零。见 [CODE-03 和 CODE-04 本地验收](deploy/evidence/asset-uat/20261218-error-code-chat/summary.md)。
- [x] 增加 Git 导出审核包、部署修订校验、幂等提交及原子审批 API。隔离验证共 44 项 HTTP 用例通过，见 [CODE-05](deploy/evidence/asset-uat/20261218-error-sync/case.json)。
- [x] 增加错误词典撤回和审计。隔离验证共 45 项 HTTP 用例通过，见 [CODE-06](deploy/evidence/asset-uat/20261218-error-sync/revocation-case.json)。
- [x] 管理页接入词典候选提交、列表、审核及撤回，并通过 [页面请求契约测试](deploy/test_asset_error_admin.cjs)。
- [x] 在真实 Chrome 中验证词典管理页与隔离应用端到端交互。见 [浏览器结果](deploy/evidence/asset-uat/20261218-error-admin-browser/result.json)和[查码终态](deploy/evidence/asset-uat/20261218-error-admin-browser/request-evidence.log)。
- [ ] 将正式秒杀产物摘要绑定到可信 Git 提交。双机只读检查已执行，当前产物缺少可信提交映射，见[核验报告](deploy/evidence/asset-uat/20261218-error-sync/deployment-commit.md)。
- [ ] 在现有 PostgreSQL 建立主机、服务、别名、部署实例、依赖、仓库、观测标签和版本化错误码表。服务通过实例关联主机，凭据只保存引用。
- [ ] 提供管理 API 和页面，支持新增、列表、详情、修改、停用、恢复、审计和引用检查。Agent 默认只读，变更需要授权和确认。
- [ ] 从部署清单、Prometheus 和授权只读 Git 仓库导入候选记录。按部署版本提取 ErrorCode.java 等定义，展示仓库、路径、提交和差异。人工覆盖保留来源，冲突待审核。
- [ ] 提供按服务和时间解析实例、精确查码、查询依赖、查看版本变更的工具。支持重试、手动同步和撤回错误导入。

#### Checklist
- [ ] 真实秒杀系统完成登记，按别名查到正确实例和监控标签。验证一机多服务、一服务多实例、跨机中间件及迁移后的历史查询。
- [ ] 从源码查得 40400 的定义，验证不同服务同码、版本变化、删除、回滚和重复同步。无权限用户看不到私有资产。
- [ ] 停用实例后新调查不再选中它，旧事件仍能还原当时部署。

### 第六阶段 · 内部文档与外部检索

**目标**　内部手册从发布到撤回均可追踪，公开技术问题按需查官方资料。

#### Tasklist
- [x] 已清除旧评测目录和对应向量，隔离默认运行语料和评测集合。
- [x] 实现手册目录与草稿、发布、撤回和回滚 API，验证环境授权、并发版本保护和审计。见 [操作说明](ARGUS-MANUALS-6.md)和 [KB-01](deploy/evidence/asset-uat/20261218-manual-catalog/case.json)。
- [x] 实现托管手册 BM25 分片、发布前建索引校验和按环境检索。验证发布切版、构建异常、撤回、回滚及重启后的召回。见 [KB-02](deploy/evidence/asset-uat/20261218-manual-bm25/case.json)。
- [x] 为托管手册 BM25 增加按环境和生效版本校验的进程内索引缓存。缓存启用后重跑切版、撤回、旧版回滚及权限测试，见 [KB-02 回归](deploy/evidence/asset-uat/20261218-manual-cache/case.json)。
- [x] 封装请求级只读 Spring AI 工具 `searchManagedManuals`，拒绝越权环境并返回版本出处。通过 `ManualSearchToolTest`。
- [x] 普通聊天和 SSE 接入明确的授权手册检索。覆盖版本出处、跨环境拒绝、撤回及现场调用为零。见 [KB-03](deploy/evidence/asset-uat/20261218-manual-chat/case.json)和[请求终态](deploy/evidence/asset-uat/20261218-manual-chat/request-evidence.log)。
- [x] Supervisor 告警入口按配置绑定检索托管手册，事件轨迹记录版本引用。见 [KB-04 与 Worker 接线验证](deploy/evidence/asset-uat/20261218-alert-manual/summary.md)。
- [x] 本地回放验证当前手册版本进入 Planner 决策、无绑定时跳过、现场采样结果进入报告及同一事件恢复。模型和采样响应由替身提供。见[本轮证据](deploy/evidence/asset-uat/20261218-manual-replay/summary.md)。
- [x] 增加仅供环境写入者使用的手册版本历史，返回分页元数据。HTTP 回归覆盖权限、游标及草稿正文保护。见[本轮 KB-01](deploy/evidence/asset-uat/20261218-manual-replay/http-cases.json)。
- [x] 在 AGENT_IP 独立实例回放真实模型调查。绑定时记录当前版，无绑定时跳过，两次调查成功并恢复到各自的原事件。见[隔离回放](deploy/evidence/asset-uat/20261218-manual-replay/summary.md)。
- [x] 手册管理页提供草稿编辑、版本并排查看、发布、回滚、撤回。见 [Chrome 验收](deploy/evidence/asset-uat/20261218-manual-replay/manual-browser-result.json)。
- [x] Git 导入从指定提交读取 Markdown，通过同一草稿和发布 API 处理；验证未提交改动不会导入、陈旧代数不覆盖当前版本。见[真实本地 Git 验收](deploy/evidence/asset-uat/20261218-manual-replay/manual-git-result.json)。
- [x] Git 来源随草稿事务保存，只有环境写入者可从版本历史读取。非法来源不会创建版本。见[来源记录验收](deploy/evidence/asset-uat/20261218-manual-replay/manual-git-provenance-result.json)。
- [x] 托管手册检索 API 增加可按环境开启的向量与混合模式。使用同库生效版本快照及本地嵌入模型。实际验证构建失败保留旧版、切换和撤回清理、回滚重建、重复启动、模型版本变化及环境拒绝。见 [KB-05、KB-06](deploy/evidence/asset-uat/20261218-manual-vectors/summary.md)。
- [ ] 复用上传、索引任务、RetrievalService。补齐文档列表、查看、编辑、版本对比、审核发布、删除和回滚。Git 和页面共用发布流程，记录作者、权限、适用服务与版本。
- [x] 验证部署回填和多实例缓存。[KB-07](deploy/evidence/asset-uat/20261218-manual-multi/summary.md) 在本机与压测机隔离 Docker 环境均通过，覆盖回填、部分完成后的重试、双实例切版与撤回、索引修订兼容检查及历史回滚。索引修订检查使用同一测试模型。
- [x] 建立独立的中文合成手册基线并在压测机复验。[KB-08](deploy/evidence/asset-uat/20261219-manual-zh/summary.md) 记录 BM25、向量、混合检索的排名及引用检查。压测机 BM25 首位 11/16，前三 13/16。混合首位 12/16，前三 12/16。三种模式的过期引用和跨环境命中均为零。
- [x] 在同一压测机和固定语料上对比中文候选嵌入模型。[KB-09](deploy/evidence/asset-uat/20261219-manual-model-compare/summary.md) 中 Qwen 0.6B 混合检索首位 23/24、前三 24/24，预热请求 P95 约 587 毫秒，4 条无答案问题中有 1 条返回无关结果。向量默认关闭。正式选型需扩大独立语料并校准误召回与耗时。
- [x] 为托管手册增加可选 DashScope 向量后端，保留 Ollama，向量继续默认关闭。压测机隔离双实例验证了回填、切版、撤回、权限及版本引用。真实 DashScope 混合检索首位和前三均为 24/24，预热 P95 约 193 毫秒，4 条无答案问题中有 1 条返回无关结果。见 [验收报告](deploy/evidence/asset-uat/20261219-manual-dashscope/summary.md)和 [配置与复验说明](ARGUS-MANUALS-6.md#启用向量与混合检索)。
- [x] 接入固定版本官方文档目录工具。普通聊天与 SSE 用显式指令在本地匹配主题，外发仅限预设官方链接的 HEAD 请求，成功后记录访问时间，离线保留本地摘要。Java 17 和 PostgreSQL 16、17 共 6 条链接实测可访问。见[操作说明](ARGUS-MANUALS-6.md#官方文档目录)和[本地定向测试及构建摘要](deploy/evidence/asset-uat/20261220-official-docs/result.json)。
- [x] 接入百炼 qwen-plus 联网搜索和版本化官方正文读取。普通聊天与 SSE 显式查询 Java 17 异步任务均命中目录外官方页面。压测机 PostgreSQL 16 锁等待走固定链接回查。本机 25 项定向测试和压测机 7 项隔离检查通过。默认关闭，见[验收记录](deploy/evidence/asset-uat/20261220-public-search/summary.md)。
- [x] 支持同一组件和版本的多个已审核主题，持久化并比较成功观测的官方正文指纹，区分正文变化和来源切换。普通聊天与 SSE 在压测机隔离实例验证，本机 28 项与压测机 10 项通过。见[验收记录](deploy/evidence/asset-uat/20261220-public-search-multi/summary.md)。
- [ ] 扩展官方文档版本和主题范围，补测 PostgreSQL 动态召回率。固定链接回查单列，不计入动态命中。
- [x] 通用上传索引在新向量准备完成后才清理旧分片。向量化失败保留旧索引，见[本机 21 项回归](deploy/evidence/asset-uat/20261220-upload-index-preparation/summary.md)。
- [x] 通用上传单实例版按完整索引结果切换，重启从持久化状态恢复最新待处理任务。本机 26 项通过，压测机真实 Milvus 4 项通过，覆盖每批写入后仅旧版可见和切换后仅新版可见。开关默认关闭。见[验收记录](deploy/evidence/asset-uat/20261220-upload-versions/summary.md)。
- [x] 完成应用 HTTP 上传、任务查询和同卷容器替换复验。支持回收已有标记的隐藏分片，保护进行中的写入和在途检索，失败后重试，默认关闭。本机 28 项、压测机 5 项通过。见[验收记录](deploy/evidence/asset-uat/20261220-upload-http/summary.md)。

#### Checklist
- [ ] 添加手册后能在对话和告警中引用，修改后只返回新版，删除后所有检索通道零命中。模拟索引失败、越权、回滚和重启。
- [ ] 内部问题只检索授权知识。公开问题返回可核查的官方出处，断网如实标注。外发请求不含内部服务名、地址、日志、密钥。
- [x] 在独立语料和集合完成检索联合复验。24 条有答案问题与 4 条无答案问题覆盖三种模式。混合检索首位和前三均为 24/24，无过期或跨环境引用，4 条无答案有 1 条误召回。见[阶段 6 联合验收](deploy/evidence/asset-uat/20261220-knowledge-joint/summary.md)。
- [x] 同一候选在压测机通过手册双实例、上传同卷恢复、官方文档联网与断网以及告警服务层回放，共 23 项功能检查。告警模型和指标为合成夹具。正式部署未改动。

### 第七阶段 · 多入口与上下文装配

**目标**　Web、飞书、手动 API 和自动告警共用意图、资源范围和工具授权。

**Web 首批已验收**　2026-12-20 同一候选在压测机独立 Docker 网络通过 26 项。[验收报告](deploy/evidence/asset-uat/20261220-web-intent/summary.md) · [配置和复验](deploy/ARGUS-7-WEB-INTENT.md)。两种聊天入口共用分流，知识咨询只查授权的当前手册，资产查询只查部署。现场读取需独立权限、显式环境和唯一部署，当前只查询带环境标签的 Prometheus 抓取状态。拒绝、否定、路径不明确和资产等请求均得到五类入口的零调用终态，正对照每个请求实际访问 Prometheus 一次。同一候选另通过 3 项 [隔离告警回放](deploy/evidence/asset-uat/20261220-web-intent/alert-regression.json)，使用合成模型和回环指标。

**Web 第二批已验收**　普通聊天和 SSE 共用模型意图结构，已有明确命令保留直达。会话里只记已确认的目标标识，每个现场请求重新验证权限和资产状态。[配置和复验](deploy/ARGUS-7-WEB-FOLLOWUP.md)。2026-12-20 在压测机同一候选通过 28 项真实百炼与 Prometheus 测试及 26 项原路径回归，见[第二批验收报告](deploy/evidence/asset-uat/20261220-web-followup/summary.md)。模型路径默认关闭。该批仅验证单实例内存模式，跨实例见第三批。

**Web 第三批已验收**　2026-12-20，同一候选在压测机通过 16 项 Redis 跨实例追问、28 项内存模式真实模型回归和 26 项默认路径回归。应用重启后仍可追问，跨实例清空、越权和停用部署均不会读取现场。[验收报告](deploy/evidence/asset-uat/20261220-web-shared-focus/summary.md) · [配置和复验](deploy/ARGUS-7-WEB-SHARED-FOCUS.md)。历史验收仍关联原构建。

**共享调查首批已验收**　2026-12-20，Web 普通聊天、SSE、手动 API 和飞书排查共用只读部署调查。发起和执行时分别核对权限和绑定，事件排查必须唯一对应当前有效部署。压测机同一候选通过 26 项 Web 回归、8 项手动 HTTP 验收和 6 组告警及飞书队列回放。[验收报告](deploy/evidence/asset-uat/20261220-shared-investigation/summary.md) · [配置与复验](deploy/ARGUS-7-SHARED-INVESTIGATION.md)。飞书仅复验本地待发送记录。历史实测保留原构建关联。

**自动告警共享调查已通过隔离验收**　2026-12-20，自动告警可使用与 Web、手动 API、飞书相同的部署调查任务。Supervisor 仅注册已获准的事件抓取工具，执行前重查授权和绑定。普通 ReactAgent 仅注册并允许执行时钟工具。压测机同一候选通过 36 项完整应用验证，以及旧流程和新自动告警的隔离回放。允许告警只查一次 Prometheus，拒绝场景不查现场，恢复沿用事件 ID。[验收报告](deploy/evidence/asset-uat/20261220-automatic-investigation/summary.md) · [配置与复验](deploy/ARGUS-7-AUTOMATIC-INVESTIGATION.md)。共享告警默认关闭，目前只提供抓取状态证据，原分析模式保留。

**全入口联合验收已执行**　2026-12-20，压测机同一候选通过 44 个普通聊天、SSE 与手动 API 场景、2 个告警回放以及 8 个飞书队列场景。核对了同一部署的查询范围、事件恢复、复盘关联和权限拒绝。[验收报告](deploy/evidence/asset-uat/20261220-all-entry-investigation/summary.md) · [逐项结果](deploy/evidence/asset-uat/20261220-all-entry-investigation/cases.csv)。

**联合验收缺口已修复复验**　2026-12-20，新候选在压测机通过 62 项。飞书复盘及证据回执展示同一事件的已存抓取样本，未发起现场读取。普通聊天与 SSE 的复盘及变更意图经真实模型各通过 4 项，程序重新校验事件权限并明确拒绝聊天变更。[复验报告](deploy/evidence/asset-uat/20261220-all-entry-review-fix/summary.md) · [逐项结果](deploy/evidence/asset-uat/20261220-all-entry-review-fix/cases.csv)。旧候选的首次缺口及原验收记录保留。

**同一候选补充验收通过**　2026-12-20，Redis 双实例 16 项、内存模式 30 项和告警相关 9 组回放通过。普通聊天和 SSE 追问“它在哪？”均只查授权资产，随后查询十分钟抓取状态各访问一次 Prometheus。原告警回放使用合成模型与回环指标，飞书只查待发送记录。[逐项审查与复验](deploy/evidence/asset-uat/20261220-phase7-closeout/summary.md) · [补充结果](deploy/evidence/asset-uat/20261220-phase7-closeout/cases.csv)。

**统一任务已通过隔离验收**　2026-12-20，`OperationTask` 覆盖部署调查、咨询、资产、复盘和聊天变更拒绝。手动按名称查询保留请求 ID。首轮发现告警内层日志上下文覆盖尝试 ID，修复后同一候选重跑全入口 62 项、Redis 16 项、内存 30 项和回放 9 组通过。[验收报告](deploy/evidence/asset-uat/20261220-unified-task-final/summary.md) · [配置与复验](deploy/ARGUS-7-UNIFIED-TASK.md)。模型意图与共享告警默认关闭，飞书仅验证待发送记录。


#### Tasklist
- [x] 各入口转换成统一任务，携带身份、来源、会话、意图、对象、时间窗和执行范围。Webhook 直接进入获准的只读调查，人工咨询默认不查现场。
- [x] 实现意图识别、别名和指代解析。歧义目标先澄清，区分咨询、状态、调查、复盘和变更。会话可继承对象，不继承上轮变更授权。
- [x] 按任务装配上下文，在工具注册和执行两处校验。复用 ReactAgent 与 Supervisor，飞书查询、复盘及调查共享事件 ID。

#### Checklist
- [x] “怎么排查”只查知识，“它在哪”只查资产，“查最近十分钟”才读授权现场。检查真实调用轨迹，覆盖否定、歧义、越权与跨会话隔离。
- [x] 从 Web、飞书和告警分别发起同一目标调查，核对权限、证据、报告和回执。现有告警演练无回归。

### 第八阶段 · 调查中复用经验和持续评测

**目标**　让已确认案例参与下一次调查，区分历史假设和现场事实。

**只读工具首批通过隔离回放**　2026-12-20，`IncidentRecallTool` 绑定当前事件和已观测异常。跨告警名称需服务、环境、症状标签、版本标签和异常一致。PostgreSQL 回放验证纠正后只读新版、撤销后不再召回，异常冲突时隐藏历史处置。[验收报告](deploy/evidence/asset-uat/20261220-memory-tool/summary.md) · [匹配条件及复验](deploy/ARGUS-8-INCIDENT-RECALL.md)。版本仅来自告警标签。

**Supervisor 首批通过隔离回放**　2026-12-20，开关默认关闭。启用后仅自动告警的非共享调查在取得现场指标和异常时可选择只读历史引用。脚本模型验证同异常保留不确定性，异常冲突时追加现场指标，报告不引用历史根因和处置。[回放及回归报告](deploy/evidence/asset-uat/20261220-memory-supervisor/summary.md)。确认、纠正和撤销已复用原审计，召回直接读取最新有效记录，无新增索引。

**真实模型开关对照通过隔离复验**　2026-12-20，三种合成场景各用 `qwen-plus` 跑一组开关对照，共六次。首轮历史调用未进入预算，第二轮候选可见但仍提前结束。最终候选启用时在取得现场指标和异常后要求尝试一次历史检查，三次均经无效选择回退实际执行，得到匹配、冲突和撤销空结果。返回案例的两次均未将历史写成本次事实，报告保留根因待验证。模型调用、实际 token、耗时和回归见[复验报告](deploy/evidence/asset-uat/20261220-recall-real-model-policy/summary.md)。报告由程序装配，结论限于本批合成回放。

**Planner 直接选择与结束复验通过**　2026-12-20，启用召回时按阶段提示当前候选。真实百炼开启组 3/3 在 15 个动作中直接选 `history`，随后直接选 `finish`，无回退。优化结束判断后，三次合计调用从第一轮的 20 次降至 12 次。保留历史检查前置条件与非法响应回退。后续需扩大复杂现场样本，核对过早结束风险。见[复验报告](deploy/evidence/asset-uat/20261220-planner-stop/summary.md)。

**双事件隔离闭环通过**　2026-12-20，压测机完整应用分别采用 Milvus 向量和 BM25 路径，在独立 Prometheus、Alertmanager、Loki 和 PostgreSQL 中完成 4 次告警及恢复。两组均在首个事件恢复后通过 API 提交合成复盘，第二次告警引用对应的 v1。已将通知中的检索参考与现场观测分开，12 条进程内回执通过。测试使用合成采样、脚本确认和本地通知接收器，保留真实演练待验。见[闭环报告](deploy/evidence/asset-uat/20261220-incident-loop/summary.md)。

#### Tasklist
- [x] 将 IncidentService.recall 封装成只读工具，按服务、环境、症状、异常和版本召回。支持跨告警名称匹配，保留案例 ID、版本、适用条件。
- [x] 复用确认、纠正、撤销和审计。查询直接读取 PostgreSQL 最新有效修订，无独立索引需回填或同步。回放覆盖演练与未确认记录的排除。
- [x] 建立端到端隔离回放，记录检索来源、工具选择、证据、耗时、模型 token 与本批误导率，确认无历史曝光时不能记为通过。

#### Checklist
- [x] 隔离对照中同异常不同根因时报告以现场证据为准。PostgreSQL 回放验证更正后只引用新版，撤销后不可召回。
- [ ] 真实演练贯通资产定位、告警、检索、取证、通知、复盘及后续召回。评测数据与正式案例完全隔离。

---

## 原四阶段执行记录

2026-12-16 的[真实环境演练记录](deploy/alerting/README.md)和[模型报告](deploy/alerting/drill-report.md)记录了初始基线。当时第一阶段主链路跑通，第二阶段尚未通过。下文包含历次任务和 2.4 至 2.6 的历史记录，后续手册调度和日志取证进展以顶部矩阵及现状文档为准。

任务清单记录实现进度，验收清单记录可复现结果。每次验收附上版本、环境、事件 ID、时间、预期和实际结果，以及脱敏后的查询或测试记录。只有本阶段验收项全部通过才能标记完成。下文的时间窗口和次数是建议的测试条件。

## 第一阶段 · 告警接收与自动初判

**目标**　真实指标触发告警后，无需人工点击就能生成事件、保存初判并记录恢复。初判只使用告警载荷，报告明确证据范围。此阶段不要求主动查日志或证明业务根因。

### 任务清单 Tasklist

- [x] 部署 Prometheus、Alertmanager、Argus 和 PostgreSQL，接入秒杀应用指标。
- [x] 接收带鉴权的 firing / resolved，按指纹和开始时间去重，提供事件查询。
- [x] 实现持久化任务、后台重试、事件模式初判和报告校验。
- [ ] 把演练固化为可重复运行的集成测试，覆盖并发、乱序、重启和失败重试。
- [ ] 增加任务失败原因和积压观测，区分模型失败、报告校验失败和已经恢复而跳过的任务。

### 验收清单 Checklist

- [x] 无令牌请求返回 401，携带应用密钥查询已知事件返回 200。
- [x] 重放同一 firing 返回 duplicates=1，仍指向原事件。见 ArgusPipelineDrill。
- [x] SeckillHealthTrafficDrill 从触发到初判约 15 秒，恢复后同一事件为 resolved，报告保留。此单次耗时不作为性能承诺。
- [x] 首次多 Agent 分析返回 REPORT_EMPTY，切换到事件模式并重建应用后原任务重试成功。只证明任务持久化及重试有效。
- [x] 并发重放 10 次只创建一个事件和一个初始任务。恢复后迟到的旧 firing 不重新激活事件，新开始时间可创建新事件。见[PostgreSQL 16 复验](deploy/evidence/asset-uat/20261221-pg16/summary.md)，新开始时间由仓储层验证。
- [ ] 固定配置下模拟模型暂时不可用，恢复后自动重试成功。持续失败达到上限后停止重试，能查询原因。
- [x] 分析中重启 Worker 或先收到恢复通知，超过租约后无永久 running 任务，旧任务不能覆盖新结果。见[租约回归](deploy/evidence/asset-uat/20261220-alert-lease/summary.md)及[PostgreSQL 16 复验](deploy/evidence/asset-uat/20261221-pg16/summary.md)。实际进程在领取后、模型调用前重启，租约时间由隔离库测试推进。

## 第二阶段 · 自主查证与故障定位

**目标**　针对一个明确实例，Agent 能根据已有证据选择下一步查询，用真实指标和日志支持或排除假设，并说明哪些结论仍无法验证。

### 任务清单 Tasklist

- [x] 先实现只读指标工具，支持 Prometheus 即时和区间查询。首批覆盖 HTTP、JVM、HikariCP，按实例和告警时间过滤。
- [ ] 配置应用日志采集与查询，统一服务、实例和时间标签。用轻量配置关联监控标签和日志来源，过滤敏感字段。
- [ ] 生产模式禁用 Mock 工具，启动时列出可用数据源。区分空结果、超时、未接入和查询失败。
- [ ] 实现“提出假设 → 选择工具 → 检查证据 → 继续或停止”的循环，限制查询窗口、调用次数和总耗时。
- [x] 保存工具调用记录、证据编号、时间和来源，支持按事件查看[诊断时间线](deploy/alerting/trace.html)。
- [ ] 报告区分观测事实、推测和缺失证据，明确标记事件模式降级。
- [ ] 在隔离测试环境准备正常流量、连接池等待、日志不可用三个可复现场景。

### 验收清单 Checklist

- [ ] 以告警前 15 分钟为起始窗口，工具返回值能与相同时间、相同实例的 Prometheus 查询及原始日志交叉核对。
- [ ] 两个实例只有一个异常时，报告准确指向异常实例，不混用另一实例日志。
- [ ] 连接池等待演练中，Agent 根据指标追加日志查询，报告引用两类证据。没有 SQL 证据时不认定慢 SQL。
- [ ] 正常流量演练不报告业务故障。日志断开时明确缺失，禁止返回模拟日志。
- [ ] 达到工具预算后流程终止，保存有依据的结论或“证据不足”。只有载荷初判的报告不计入自主诊断成功。

### 第二阶段补充 · 手册检索和调查决策

目标是让新告警复用现有工具和向量知识库，无需新增 Java 告警分支。

#### Tasklist
- [x] Supervisor 自动调查首轮由策略调用 queryInternalDocs，复用 RetrievalService、Milvus 和原目录索引任务。
- [x] 由模型从注册的指标、日志、工作区及实例获准的数据库工具中选下一步。保留参数绑定、预算、防重复和报告证据校验。
- [x] 现场快照改由规则注解 snapshot=database 触发，独立于模型。飞书显示文案移到 alert-messages.properties。
- [x] 导入 [8 份手册](deploy/runbooks)，[双场景回放](deploy/runbook-replay.txt)验证不同的调查路径。

#### Checklist
- [x] 新告警 NewCacheLatency 通过 REDIS_SECONDS 召回 Redis 手册，不查连接池。
- [x] 连接池手册召回后，PENDING、ACTIVE、MAX_POOL 的选择记录为 model。
- [x] 检索结果不计入现场证据，未匹配和服务异常分别标记 EMPTY 和 UNAVAILABLE。
- [ ] 模拟 Milvus 网络中断，验证完整调查降级链路。

新增手册使用 deploy/runbooks 下的 Markdown，首行以 Runbook、告警名和空格开头，最先出现的受支持指标代表主指标。自动路径只接受召回结果中符合格式且告警名或主指标相符的片段，优先同名，最多 600 字符。用现有 POST /api/index/tasks 提交容器内手册目录的 directoryPath，检查任务状态及实际检索 ref。运行实例使用独立集合 argus_runbooks_17，未部署 Redis 时 CACHE_EMBEDDING_ENABLED=false。集合配置作用于该实例的整个 RetrievalService。独立 eventOnly 路径未接入。

### 第二阶段补充 · 日志按需取证与 CLI

目标是让 Supervisor 在一次告警内用有限上下文核实日志证据，复用现有 Planner、Executor 和事件追踪。

#### Tasklist
- [x] P0 将 Loki 脱敏样本写入事件隔离 JSONL，限制容量与存活时间，模型只接收索引和摘要。
- [x] P0 使用断网、非 root、资源受限的容器，允许 Planner 选择 jq、grep 和统计管道，禁止传入路径及任意 Shell。
- [x] P0 复用告警实例和时间校验、调查预算与 trace，保留数据库和业务影响调查。
- [x] P0 对比同一批日志的工具返回量、实际模型用量、调用次数、延迟与异常识别结果。
- [x] P0 自动调查分页读取 Loki，限制窗口大小，标明截断，支持查看异常邻行的状态和耗时。
- [ ] P1 建立服务到部署版本及仓库映射，再开放只读 Git 调查。
- [x] P1 独立接入公开文档搜索，限制外发字段。仅允许固定公开术语，见[阶段六隔离验收](deploy/evidence/asset-uat/20261220-public-search/summary.md)。

#### Checklist
- [x] 非空日志可查到行号或异常统计，空日志不额外调用 CLI。
- [x] 越界、超时、工作区故障有明确结果，故障时不回传正文。
- [x] 真实 Loki 样本回放，检查脱敏、隔离、清理与 Agent 决策记录。
- [x] [万行访问日志回放](deploy/evidence-cli/k6-bulk-trace.txt)命中窗口中段全部 3 次代理超时。
- [ ] 用真实应用异常栈验证 Alloy 采集和业务请求关联。
- [ ] Git 版本与运行服务一致，联网检索不发送内部数据。

[2026-12-17 隔离回放、Token 对照与部署说明](deploy/evidence-cli/README.md)

## 第三阶段 · 故障事件链、反馈与长期记忆

**目标**　能从一次故障还原告警、证据、判断和处置过程，并让下一次诊断引用经过人工确认的经验。

### 任务清单 Tasklist

- [x] 建立故障记录，关联原始告警、工具调用、报告、反馈与恢复时间，保留各自 ID。
- [x] 按环境、服务、时间和症状提出合并建议，允许人工合并、拆分和纠正。
- [x] 提供确认、纠正、撤销接口，记录操作者、版本及理由。恢复和根因确认分别管理。
- [x] 从已确认复盘提取症状、根因、适用条件、处置和验证结果。排除演练及未确认推测。
- [x] 先用 PostgreSQL 按服务、症状和错误码召回，单独标注历史经验和当前证据。

### 验收清单 Checklist

- [x] 用故障 ID 能按时间还原全部关联事件，合并后再拆分不丢原始记录。
- [x] 自动恢复、未经确认的 AI 结论及演练均不会进入正式记忆。
- [x] 人工纠正后，相似案例能召回修订版及来源。撤销后旧结论不再被引用。
- [ ] 同症状不同根因的对照测试中，当前证据与历史经验冲突时，报告指出冲突并保留待验证项。

[复盘接口与隔离验收](deploy/alerting/incident-memory.md)　已有异常类型冲突单测和无日志回放。后续[阶段 8 隔离对照](deploy/evidence/asset-uat/20261220-incident-loop/summary.md)已覆盖合成同异常不同根因、纠正及撤销。上方验收项保留，待进一步验证真实冲突报告和待验证项。

## 第四阶段 · Bot 通知与交互排障

**目标**　值班人员在一个授权会话内收到告警、查看证据、继续排查、确认或纠正根因，并收到恢复通知。

### 任务清单 Tasklist

- [x] 选择一个通知渠道，在测试会话接入告警、分析完成和恢复消息，按事件 ID 串联。
- [x] 建立持久化投递记录、幂等处理、限频、失败重试与补发机制，通知失败不阻塞分析。
- [x] 接入查看证据、继续排查、确认和纠正操作，校验身份、权限及事件版本。
- [x] 对消息和日志摘要脱敏，记录交互审计。默认只允许只读排查。

### 验收清单 Checklist

- [x] 一次演练的触发、报告、恢复均能定位到同一事件。重复投递不重复提醒，先恢复后出报告不会改回告警中。
- [ ] 通知渠道中断时事件照常入库和分析，恢复后能补发，过期消息明确标注当前状态。
- [ ] 授权用户能继续排查并提交反馈，重复点击只生效一次，未授权操作被拒绝且有审计记录。
- [x] 使用隔离测试记忆完成两轮演练，第二轮可追溯第一轮确认的经验，正式记忆不受污染。见[阶段 8 双事件闭环](deploy/evidence/asset-uat/20261220-incident-loop/summary.md)，复盘由脚本确认，飞书走本地接收器。

[飞书接入与命令](deploy/alerting/feishu.md)　持久化队列和命令权限已通过隔离 PostgreSQL 测试。[真实群两轮主动告警验收](deploy/alerting/feishu.md#2026-12-17-主动告警演练)。继续排查目前仅查 UP。

## 2.4–2.5 复用现有 Supervisor 编排

### 改造前的现状与目标

手动入口 ChatController → AiOpsService → SupervisorAiOpsRunner。自动入口 AlertAnalysisWorker 原先执行 AlertInvestigation，再按 event-only 选择直接生成或 Supervisor，简单切换可能重复查证。原编排已有 AiOpsExecutionContext、计划捕获与执行校验、调用去重、步数和超时限制。Planner 仍能绕过 Executor 查工具，历史提示词与 Loki 参数不一致。原测试明确拒收空输出和中间计划，保留此约束。

目标是一次告警只跑一条调查路径。复用现有上下文、拦截器、工具和报告校验，保留轻量路径用于回滚。暂不增加调度框架、记忆表或新的 Agent。

### 任务清单

- [x] 用原编排测试复现提前结束，补充 Supervisor、Planner、Executor 的步骤追踪，避免记录原始提示词和敏感参数。
- [x] 适配实例、告警窗口和 Loki 工具。限制 Planner 直接执行工具，按旧拦截器校验 Executor。
- [x] 复用报告校验器，区分有效报告、部分报告及缺失报告，防止 JSON 计划充当结论。
- [x] 回放历史告警，比较实际调用与轻量路径。保留原有 HTTP 接口与 Worker 任务调度。

### 验收清单

- [x] 既有编排、重复执行、超时、错误计划及报告校验测试通过。
- [x] 自动入口无双重调查，追踪可区分计划、工具实际状态与退出原因。
- [x] 真实回放能查到同一实例的历史指标与日志查询结果，空日志不作业务正常依据。
- [ ] 真实异常正例验证并对比稳定性后，再决定是否移除轻量路径。第一阶段并发、乱序与租约验收仍保留。

[指标与日志联查验收记录](deploy/alerting/README.md#指标与日志联查)


首轮回放中 Supervisor 将执行计划反复交回 Planner，工具调用为零。现保留原图，由规则按计划路由，Planner 和 Executor 继续使用模型。常驻实例已切换，详见 [Supervisor 验收记录](deploy/alerting/README.md#supervisor-回放)。

## 2.6 隔离故障定位验收

**目标**　在同一时间窗内查到异常指标和关联日志，用相同告警、不同错误的对照组检查诊断是否跟随证据变化。

### 任务清单

- [x] 隔离采集、日志、事件库和 Agent，使用小型测试服务触发真实异常。
- [x] 补充 HTTP_5XX_RPS 查询和实例范围测试，复用 PENDING 与按 businessTraceId 查日志的工具。
- [x] 对比连接获取超时、Redis 读取超时和参数转换失败，记录首轮误判并增加演练报告校验。

### 验收清单

- [x] 三组均命中异常指标与对应日志，同为 5xx 的两组能区分直接异常。
- [x] 同一数据回放校验演练标识、结论边界及步骤追踪。第三轮三组均包含异常类型和待验证声明，[记录与局限](deploy/alerting/README.md#隔离故障验收)。
- [ ] 在隔离的秒杀应用副本中验证实际框架指标、告警规则触发和恢复，重复运行评估稳定性。
- [ ] 确认演练数据不进入正式记忆，再推进第三阶段。

### 2026-12-17 现场验收
- [x] 订单查询阶梯负载触发临时规则，自动分析并主动发送触发、分析、恢复通知。详见 deploy/alerting/README.md。
- [ ] 补齐主机内存采集，在可控实验中校准正式阈值，验证异常日志与业务 traceId 的关联。

### 2026-12-17 连接池演练
- [x] 隔离秒杀副本触发真实 Hikari 等待告警，四步取证、飞书通知、恢复及清理。见 deploy/alerting/README.md。
- [ ] 以只读方式采集数据库锁等待，区分连接耗尽的直接症状和阻塞来源。验证同一业务 traceId 的关联。

### 2026-12-17 数据库证据验收
- [x] 配置实例到数据库的映射，首次告警提交后保存只读快照，三项查询均在隔离演练中获得数据。详见 [数据库诊断记录](deploy/alerting/database-diagnostics.md)。
- [ ] 将应用请求与实际锁等待线程关联，验证业务 traceId。常驻实例未开启表慢日志。

### 2026-12-17 第三阶段复盘验收
- [x] 复用事件步骤生成只读复盘。真实演练 fa023bbf-d057-476e-8bb2-34b6221da74d 返回 7 条证据，旧演练 44d14545-b050-452d-b847-8cb703f13696 返回 4 条。两者版本均为 0。
- [x] 独立 PostgreSQL 验证合并拆分、演练隔离、版本冲突、确认召回、纠正和撤销。测试库已清理。
- [ ] 飞书群实际发送 argus 复盘 事件UUID 验证回执。待真实事件由有权限的复盘人确认后，再验证后续相似告警的历史案例引用。
