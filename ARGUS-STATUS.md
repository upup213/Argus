# Argus 当前现状

## 2026-12-23 工作台 HTTPS 直连已启用

- [x] 压测机的 Nginx 增加主网卡 443 映射，保留回环入口，直连限制为本次 Windows 客户端的出口 IPv4。后端 9900 仍仅绑定服务器回环地址，未重启后端。服务器本地保存来源白名单。
- [x] 证书包含直连 IP。Windows 直连验证首页和脚本 200、健康 UP、未认证资产接口 401。Chrome 默认提示自签证书不受信任，按 SSH 核对的公钥限定信任后加载工作台成功。旧回环证书已换，未修改系统信任库。[访问和回退](deploy/alerting/web/README.md#从本机访问)

## 2026-12-23 工作台前后端独立部署完成

- [x] 压测机运行 `f8dec40`。独立 Nginx 容器负责 Vue、HTTPS 和 API/SSE 代理，后端仅提供 API。前端发布和回退均未重启后端，单独重建后端也未重启 Nginx。
- [x] 真实 Chrome、聊天与 SSE、加密会话恢复、同源鉴权和监控复核通过。新入口为压测机回环 443，使用 SSH 转发和自签测试证书。旧 9900 仅用于后端。飞书常驻开关保持开启。[验收结果](deploy/evidence/asset-uat/20261223-web-split/summary.md) · [访问和发布说明](deploy/alerting/web/README.md)

## 2026-12-23 飞书通知文案已更新

- [x] 压测机应用已更新到 `50c53d4`。三类通知均说明告警事件编号及用途，最后一行可直接复制。证据和复盘回执区分告警事件编号与复盘主事件编号。[配置与命令](deploy/alerting/feishu.md#群命令)
- [x] JDK 17 与隔离 PostgreSQL 16 下，FeishuQueueTest、IncidentReviewTest、AlertManualReplayTest 共 10 项通过，含复制恢复通知命令取证。用上一轮演练记录在本地渲染核对，未追加外发。上一轮真实投递对应旧包。
- JAR SHA-256 为 `7f4c951a8f9b30c4934c0629a7f14524eedbc2ca2b53b1f1045670cce5444a47`。与前包逐项比较，仅 FeishuQueue.class 内容变化。应用 UP，飞书保持开启，原有 41 条投递记录未变，无积压。旧包备份在压测机 `/opt/argus/releases/notice-20261223-150506`。

## 2026-12-23 飞书常驻自动推送已开启

- [x] 压测机沿用应用提交 `481a03a`，保留 29 条旧事件。仅跳过 10 次已恢复演练可产生的 30 条历史通知，没有删除事件或伪造已发记录。
- [x] 秒杀服务真实堆内存采样触发限时规则。Prometheus、Alertmanager、Argus 分析与飞书接口联验通过。触发、分析、恢复同一事件，三条通知各投递一次。临时规则已撤，5 个抓取目标和 13 条规则正常，待发为零。[验收报告](deploy/evidence/asset-uat/20261223-feishu-push/summary.md)
- 本轮验证飞书平台接受通知。真人已读、入站命令、中断补发和自然事故后的人工复盘召回未纳入本次演练。

## 2026-12-22 至 23 日（北京时间）蓝图收尾 · 已换版，部分现场验收待观察

[本轮报告](deploy/evidence/asset-uat/20261222-closeout/summary.md) · [常驻请求](deploy/evidence/asset-uat/20261222-closeout/check.txt) · [隔离审计](deploy/evidence/asset-uat/20261222-closeout/audit.csv) · [真实模型对照](deploy/evidence/asset-uat/20261222-closeout/cases.csv)

压测机当前应用提交 `481a03a2105834a5bdeadfd9058cf51b6afa65b6`，JAR SHA-256 为 `2b0c7e158eed0ed2f49796fd1339711e8c2c0ca61f9d3b8734116bcc67b7b625`。回退目录为 `/opt/argus/releases/20261223-000232`。原有 29 条事件保留。常驻 investigator 仅限 verified-51 只读调查，凭据只保存在服务器受限配置。以下旧版本记录均按当轮状态解读。

- [x] 普通聊天与 SSE 的资产登记停用已完成影响预览、确认、取消、审计与并发复验。仅在隔离环境写入临时部署，未控制业务进程。
- [x] 秒杀固定提交重建的 335 个文件内容与运行产物一致。已导入 18 条真实错误码，常驻两入口查码和后续调查均通过。两个包的整体摘要不同，保留事后内容映射的证据边界。
- [x] 修订版召回、冲突与撤销经真实模型和隔离数据六组对照通过。独立 PostgreSQL 16 回归 237 项通过、6 项跳过，49 个 HTTP 场景全部通过。
- [x] 飞书测试群收到唯一一条验收消息，用户已确认回复。依据为用户反馈。
- [ ] 机器人接收回复并关联原消息尚无系统证据。历史消息查询缺少权限。该轮常驻自动外发关闭，12 月 23 日下午已开启。
- [ ] 尚无非演练事件。自然跨服务故障、真实通知及人工纠正后的自然召回、业务 traceId 与异常栈或锁等待关联，以及长期评测仍需现场证据。

## 2026-12-22 Web 自主调查与 Ask · 本轮通过

[联合验收报告](deploy/evidence/asset-uat/20261222-rca/summary.md) · [请求级证据](deploy/evidence/asset-uat/20261222-rca/requests.csv)

压测机常驻应用为 24ba416，已开启模型意图。真实模型、指标和日志取证在独立实例通过，常驻只读账号拒绝调查已验证。关联事件使用隔离数据，真实自然故障闭环单独验收。问题只用于选择部署或事件，等待上限 15 分钟。

当前提交为 24ba416c2378780fcd410b980f4d8b22d765ea55。JAR SHA-256 为 ec7255c214445900a69159b164c56d8f69d63b798c92a2e8e923bf55f8d5b7d2。回退目录为 /opt/argus/releases/20261222-232920。原有 29 条告警保持不变，未调整常驻账号权限，飞书仍关闭。

- 后端回归 242 项，236 项通过、6 项跳过，HTTP 验收 49 项通过。
- 普通聊天和 SSE 均已接入只读调查。工作台通过 Chrome 的目标单选、刷新后续答、重复点击、手动补充、不确定、取消、撤权和过期验证。刷新恢复需事先启用本地加密历史。
- 变更预览与二次确认、可信业务版本绑定、自然故障及外部通知闭环仍待验收。

## 2026-12-22 蓝图最终验收 · 早期记录

[联合报告](deploy/evidence/asset-uat/20261222-final/summary.md) · [HTTP 逐项结果](deploy/evidence/asset-uat/20261222-final/http.csv)

压测机常驻应用已更新至 `7bda145d0f0c694e02a6192ef2af9e55b4f0cf45`。已修复无服务范围的数字查码猜测，以及知识中心加载期间切换导致待审列表漏查。真实 Chrome、49 个 HTTP 场景和独立 PostgreSQL 16 回归通过。第九阶段的功能验收与全蓝图验收分别记录。

常驻 JAR SHA-256 为 `3d2f9f43149f3d36b3a043b062f2a17f834cc371a35da0b71fe77c8aea0478ac`。常驻未启用模型意图、飞书或多供应商切换。聊天根因调查、变更确认、业务版本绑定和外部闭环仍待验收。

## 以往版本记录

2026-12-22 压测机常驻应用已升级至 `bcd0e66c5215710d48b6c6640045444cd2dfcf94`。[联合验收](deploy/evidence/asset-uat/20261222-asset-probe/summary.md) 覆盖授权跨服务指标、Loki 日志摘要、无关告警对照和三项依赖调查。复验后 29 条事件，5 个抓取目标在线，13 条规则健康，活动告警为零。

2026-12-22 常驻测试应用更新至 `8f44b8c53de99307f1f89b4e4533a8a53f9c3cc6`。Redis、MySQL、RabbitMQ 共用通用指标目录和查询工具。历史演练窗口复验通过，保留原失败记录。[验收与构建摘要](deploy/evidence/asset-uat/20261222-catalog/summary.md)

2026-12-22 [双机 Redis 受控演练](deploy/evidence/asset-uat/20261222-redis-drill/summary.md) 关联和恢复通过，Redis 自动分析未通过。原 13 条规则已还原，活动告警为零，常驻库保留两条已恢复的演练事件。

2026-12-22 [双机监控和真实拓扑回放](deploy/evidence/asset-uat/20261222-monitor/summary.md) 通过。常驻采集覆盖秒杀、Redis、MySQL、RabbitMQ 和 Argus Worker。真实拓扑与抓取标签已用模拟告警验证。自然发生的多服务告警和外部通知送达仍待验证。

2026-12-22 [真实依赖联合验收](deploy/evidence/asset-uat/20261222-joint/summary.md) 已完成限定场景。双云、Prometheus、Loki、Ollama 同应用切换及独立监控本地送达通过。

2026-12-22 压测机常驻测试版已升级至 `c8849178fb6f1f568f09f809a8653eb7a2f11811`，JAR SHA-256 为 `554ad382206d8b8dd91bdf6fed35f76f46eab6ae5dc704db6c151416db72c227`。健康 UP，飞书关闭，调查容灾默认关闭。[自主调查与跨服务关联验收](deploy/evidence/asset-uat/20261222-investigation/summary.md)

上一轮记录 · 2026-12-22 压测机已升级 d854946，健康 UP。告警分组、并行、重试及模型降级的范围和验证见[可靠性报告](deploy/evidence/asset-uat/20261222-alert-reliability/summary.md)。自动分组和跨云切换默认关闭。以下为历史快照。

2026-12-18 工作区快照 · [目标蓝图](ARGUS-BLUEPRINT.md) · [阶段计划](ARGUS-PLAN.md)

本文依据工作区代码和既有演练记录整理。本次整理未重部署或重新压测。已跑通的主线是自动告警、受限调查、事件记录和飞书交互。尚不能仅凭一句服务名，在所有入口可靠定位并调查正确部署。

## 5.1 验收状态

**E2E-05 和 REG-03 均为 PASS**。2026-12-18 在 AGENT_IP 独立实例以单行日志配置完成定向复验，见[本轮定向复验报告](deploy/evidence/asset-uat/20261218-175019/summary.md)和[候选包复验手册](ARGUS-5.1-5.2-RETEST.md)。5.1 原 8 项复验通过记录及 5.2 隔离通过记录仍见[原联合验收报告](deploy/evidence/asset-uat/20261218-163443/summary.md)。正式远端继续运行原 5.1，本轮未发布。

### 前期记录

普通和流式聊天支持“秒杀系统部署在哪”这类固定问法。资产 API 支持按账号、环境和时间查询，部署版本保留修改前后值。详见 [资产接口、迁移与回滚](ARGUS-ASSETS.md)。后文涉及资产缺口的描述保留为本次变更前的基线。

2026-12-18 测试 Agent 已在双机核实真实映射并登记 verified-51。真实普通聊天和 SSE 正向通过，原始报告位于 deploy/evidence/asset-uat/20261218-144428。整体结论为不通过，48 项中 38 通过、8 失败、2 受阻。失败集中于 HTTP 异常映射，远端零现场调用证据仍缺。另发现内存会话注册冲突，测试中已恢复远端并新增内网 Redis。未接入飞书资产查询或网页个人凭据，调查实例白名单未扩大。

本地随后修复 HTTP 异常映射和会话实现互斥注册。57 项测试全部通过，其中 HTTP 验收类内部 35 项全部通过，见 deploy/evidence/asset-uat/20261218-local-fix。修复尚未部署远端，不能以本地复测替代远端验收。原始报告及证据保持不变。

## 入口和执行路径

| 入口 | 当前路径 | 边界 |
|---|---|---|
| /api/chat、/api/chat_stream | [ChatController](src/main/java/org/example/controller/ChatController.java) 调用 ChatService 的 ReactAgent | 注册知识、指标、可选日志和 MCP 等工具，咨询与现场查询缺统一隔离 |
| /api/ai_ops | 手动 Supervisor | 与普通会话分开，尚无统一资产解析 |
| /api/alerts | Webhook 入库， [AlertAnalysisWorker](src/main/java/org/example/alert/AlertAnalysisWorker.java) 领取任务 | 存在 eventOnly 和 Supervisor 两条路径，不能从 succeeded 推断模型查过日志 |
| 飞书长连接 | [FeishuQueue](src/main/java/org/example/alert/FeishuQueue.java) 处理通知和证据、排查、复盘、确认、纠正、撤销等命令 | 已有主动通知和权限审计，命令“排查”目前只查 UP，未完整进入 Supervisor |

### 自动调查中谁决定下一步

1. 程序绑定 instance、告警前 15 分钟窗口和可选 businessTraceId。[告警规则](deploy/alerting/rules.yml) 中的 snapshot: database 可触发瞬时数据库取证。快照和模型工具选择分开看。
2. [SupervisorAiOpsRunner](src/main/java/org/example/agent/aiops/SupervisorAiOpsRunner.java) 复用 Planner 和 Executor。自动调查首轮由策略调用 queryInternalDocs。compactGuide 从召回结果选择格式合规、告警同名或主指标匹配的手册，最多保留 600 字符。
3. 模型在可用指标、日志、工作区、数据库取证与结束动作中选择。[执行上下文](src/main/java/org/example/agent/aiops/AiOpsExecutionContext.java) 和 [执行拦截器](src/main/java/org/example/agent/aiops/PlanEnforcementInterceptor.java) 约束参数、范围、重复调用和预算。基础预算 6，自动调查增加 1，有 CLI 样本再增加 1。单工具 5 秒，调查上限 60 秒。非法输出可能触发程序回退。
4. 程序校验证据并生成报告。[IncidentService](src/main/java/org/example/alert/IncidentService.java) 可按同服务、环境、告警名附上最多 3 条已确认案例，排除演练。召回发生在报告阶段，Planner 尚未用案例决定下一步。

排查行为时按事件 ID 查看 [数据库结构](src/main/resources/db/alert-events-schema.sql) 中的 alert_events 和 alert_trace_steps，再对照 [回放轨迹](deploy/runbook-replay.txt)。先确认路径、工具是否开放和实际调用，再看过滤条件、结果状态与回退。EMPTY 只说明该次查询没有匹配记录。

## 当前数据与部署

- 既有部署中 AGENT_IP 是 Agent 兼压测机，AVILIBLE_IP 是秒杀服务机。后者运行 seckill-app、MySQL、Redis、RabbitMQ 和 Alloy。源码模块数不能用来推断部署数。配置和监控标签尚未形成资产库。
- PostgreSQL 保存事件、轨迹、事件成员、历史版本和飞书记录。会话可使用内存或 Redis。既有 Agent 机未部署 Redis，关闭 embedding 缓存后直接向量化。
- [日志工作区](deploy/evidence-cli/README.md) 对接 Loki。自动查询每页 1000 条，受 20 页、12000 行、估算 3 MB 和 3.5 秒分页预算限制。隔离容器无网络、非 root，文件 30 分钟过期。只开放 exceptions、timeouts、failures、context 等固定操作。
- [内部手册](deploy/runbooks) 共 8 份。[RetrievalService](src/main/java/org/example/service/RetrievalService.java) 已有向量与关键词检索相关实现，已有 /api/upload 和 /api/index/tasks。版本审核、撤回、全索引清理和权限管理仍待补齐。
- 既有清理记录显示工作区移除 2148 份旧语料，biz 中清除 22227 条对应向量，复查该来源为零。正式部署使用 argus_runbooks_17，仓库默认集合仍需核对。eval 仍有离线材料。清理相关配置变更尚未重新部署，既有本地回归 58 项中 55 通过、3 跳过。

## 演练能证明什么

| 记录 | 观测结果 | 仍需验证 |
|---|---|---|
| [数据库演练](deploy/alerting/database-diagnostics.md) · fa023bbf-d057-476e-8bb2-34b6221da74d | 活跃连接 30/30，等待峰值 34，30 个线程等待元数据锁，应用出现获取连接超时 | 尚未把具体业务请求、应用连接与持锁线程逐一关联。禁止写入正式记忆 |
| [访问日志](deploy/evidence-cli/k6-access-trace.txt) 与 [大批量日志](deploy/evidence-cli/k6-bulk-trace.txt) | 2990 条代理日志经 Alloy 采集。另一次 10291 条代理日志分 11 页读取，找到 3 条注入超时 | 大批量样本直写 Loki，绕过 Alloy，且使用旧调度。需用当前版本验证真实应用异常栈 |
| [手册回放](deploy/runbook-replay.txt) | NewCacheLatency 通过 REDIS_SECONDS 匹配 Redis 手册。连接池场景选择等待、活跃、容量、5xx 与日志 | 两次均为模拟告警调用真实工具，未制造新的业务故障 |
| [复盘机制](deploy/alerting/incident-memory.md) 与 [飞书接入](deploy/alerting/feishu.md) | 已有反馈、复盘、通知与查询路径 | 仍需验证通知中断补发、真实授权确认后的跨事件引用，以及案例与现场冲突 |

## 下一处缺口

缺少统一的部署事实来源。先完成阶段 5.1 的服务别名到实例和观测标签查询。依赖管理、Git 版本映射、错误码字典、官方搜索、统一意图和调查前经验召回均属于后续工作。第一至四阶段仍需补并发、乱序、租约、降级及真实链路验收，详见计划。
