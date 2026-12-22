# Argus 蓝图收尾验收

本轮于 2026-12-22 开始，压测机在北京时间 2026-12-23 00:02 换版。**可控场景通过，自然事故和飞书真人回执仍待验证。** 本轮没有压测、注入故障或停止业务实例。前次[全景检查](../20261222-final/summary.md)和[调查与追问验收](../20261222-rca/summary.md)留作历史基线。

## 运行版本与复验

- Argus 应用提交 `481a03a2105834a5bdeadfd9058cf51b6afa65b6`。从独立 Git 工作树执行 `mvn -B clean package -DskipTests`，回归单独运行。仓库根目录执行 `git ls-tree -r 481a03a -- pom.xml src/main frontend`，原始字节的 SHA-256 为 `ff29a74965804c3544405cd44fd01b796f8446eedcfcc09030060a803f51c87e`。
- 构建、上传及压测机应用容器内的 JAR SHA-256 均为 `2b0c7e158eed0ed2f49796fd1339711e8c2c0ca61f9d3b8734116bcc67b7b625`。新版本用原 Compose 文件只重建 app，保留 29 条事件和原账号权限。见[换版记录](roll.txt)和[常驻请求终态](check.txt)。采集启用 `argus.observability.request-evidence=true`、`logging.pattern.level=%5p`。每条追踪 ID 核对唯一 COMPLETE 终态、异步标记和五类调用计数。
- [Maven 回归](maven.txt)使用独立 PostgreSQL 16。首轮旧库模拟因新增外键阻止删除资产表而失败，修正测试夹具先移除依赖表，保留应用外键。全量重跑 243 项，237 通过、6 跳过、失败和错误为零。跳过的项目涉及外部资料、手册向量与离线索引评测。[HTTP 验收](http.csv)49 项全通过，属于上述回归。前端 build、test、sync 通过。新脚本和测试修正不改变应用包。
- [常驻 Chrome](browser.json)以 real-reader 复验工作台、只读权限、拓扑、告警、会话加密恢复和两种聊天入口。两个资产查询请求均零模型、零规划、零执行、零指标、零日志调用。健康检查 UP，Prometheus 5 个目标和 13 条规则正常，Loki 就绪，无积压。29 个事件键均唯一且已恢复，26 条分析成功、0 条失败。
- 备份在压测机 `/opt/argus/releases/20261223-000232`，含旧应用、配置和数据库。回退至上一个工作台版本时恢复旧 JAR 和配置、只重建 app 并核对健康。新增审计表可保留，旧包不处理确认卡片，旧配置不含新账号。已审批词典和资产修订不会随 JAR 回退。恢复换版前数据库会丢失备份后写入，需先对账。更早的 5.1 无法解析依赖资产，不能只替换 JAR。

## 蓝图六类对话

| 用户目标 | 验证结果 | 证据 |
|---|---|---|
| 询问排查方法 | 咨询未读现场指标 | [隔离请求](suite.txt) |
| 定位秒杀部署 | 压测机普通聊天和 SSE 均命中 seckill-01，五类调用为零 | [常驻](check.txt) |
| 追问 40400 | 两个入口都返回精确提交、Java 路径和行号，五类调用为零 | [查码](check.txt) |
| 查最近十分钟状态 | 使用会话目标读取 Prometheus，未调用 Loki | [隔离请求](suite.txt) |
| 调查本次连接超时 | 常驻账号追问均实际调用模型、Planner、Executor、Prometheus 和 Loki。隔离关联事件自动取证，歧义才询问用户 | [常驻](check.txt)和[隔离](suite.txt) |
| 把旧实例停用 | 原会话 Redis 只预览并取消。独立测试部署通过普通和 SSE 两次确认，审计可还原新旧版本 | [接口](registry.txt)和[审计](audit.csv) |

### 停用登记

模型意图开关为 `argus.chat.model-intent=true`。使用获授权写账号先问“Redis 部署在哪？”，再问“把旧实例停用”。也可给出明确的部署 ID。服务端不会推断哪台机器最旧。预览卡展示环境、部署、服务、主机、版本、剩余实例和直接依赖，最后一个有效实例另有提示。预览 10 分钟有效。点击确认并接受对话框后才提交结构化决定，文本“确认”和调查答复均不授予写权限。实际服务、容器和监控配置不变。

普通响应携带 `change`，SSE 发送同名事件。决定只提交卡片 ID 与 CONFIRM 或 CANCEL。服务端锁定对应预览，复核账号、环境、会话目标、写权限、版本和影响，再以同一事务写入资产历史和审计。资产修订可用现有恢复候选流程复核。到期时不能执行，点击过期预览后才写 EXPIRED。

在隔离 ws 实例依次执行 [34 请求调查检查](../../../verify_investigation.py)、[登记检查](../../../verify_registry_disable.py) 和 [Chrome 脚本](../../../verify_investigation.cjs) 的 registry 模式，要求 `ARGUS_ISOLATED_FIXTURE=true`。登记脚本创建测试资产，不能指向常驻库。两种入口均验证跨用户、跨会话、错误环境、过期、拒绝无效操作、撤权、焦点变化、修订冲突和并发重复确认。停用后现时解析排除目标，历史时点仍可查。Chrome 另测调查模式 single 和 expiry，包括续答、取消、不确定、撤权、过期。两轮隔离审计共 30 条，8 次写入均为临时部署。常驻库无停用记录。

## 业务提交与 40400

业务机用独立索引把实际构建源码记录在 `codex/artifact-f1a71e1f3b3ed7094e240387737b09b2bc909fd5`，原分支和工作区保留。Git 提交 `f1a71e1f3b3ed7094e240387737b09b2bc909fd5`。检出该提交中的 Dockerfile、.dockerignore、根 pom.xml 和五个模块，执行 Docker build 阶段构建。见[输入清单](service-input.sha256)及[对比摘要](service-build.json)。

运行 JAR SHA-256 为 `6099e7fac3a26305b5fa5578c73d0da348f4aaabae7e0a99404405f9a3dcf79a`。重建包为 `5bf4e13bcf5ac7ac5dc761af8c0882189c35797e909bb340d09e8004bcce6552`。按条目名和未压缩内容逐项比对，四个内部模块 JAR 递归展开，第三方 JAR 整包比较，335 项相同。另用 JDK 21 按 release 17 离线编译，124 个类和 5 个资源完全一致。由此建立事后内容映射，原镜像未写入 revision，无法证明最初构建的提交身份或整个 ZIP 字节一致。

使用仓库内导出工具从该提交读取 `common/src/main/java/com/seckilllab/common/result/ErrorCode.java`，18 项通过 initializer 提交和审批，候选 `c0b6778f-f0c2-466a-80e6-273621d3bf4b` 绑定 verified-51 / deployment-seckill-01 修订 3 和运行包摘要。本次同一写账号审批，未验证双人词典审批。真实只读 GET /api/orders/ARGUS-DRILL-000 返回 HTTP 404、40400、订单不存在，traceId 为 `281500960a9241d0874563b7c33f731a`。枚举第 17 行定义 NOT_FOUND 和“资源不存在”，DefaultOrderService.java 使用“订单不存在”覆盖通用文案。容器和 Loki 未匹配该 traceId，业务异常栈与数据库锁等待未获证实。

## 常驻调查和经验评测

新账号 investigator 仅限 verified-51，investigate=true、writer=false、admin=false。凭据在压测机 `/opt/argus/assets-51.properties`，权限 0600。服务端验证写入、管理员列表和跨环境均为 403。先问秒杀部署，再追问“40400 是什么？”和“帮我查这次连接超时的原因”。这验证了真实取证能力，未将问题里的连接超时视为已发生故障。

真实 qwen-plus 与隔离 PostgreSQL 16，指标和日志均为测试数据。先确认 v1、再以另一复核身份纠正至 v2，撤销组随后撤销。关闭和开启历史召回各三组。开启时三次均由模型选择历史工具，命中、冲突均仅引用 v2，撤销返回空。未把历史根因或操作直接当作本次结论。关闭组合计 10737 ms、输入 7143 和输出 75 tokens，开启组合计 5705 ms、输入 2710 和输出 15 tokens。小样本结果不用于推算长期成本。

[首轮](initial/cases.csv)评分固定查 v1，导致两项误判。更新版本校验后重新运行真实模型，[六组结果](cases.csv)及[工具耗时和用量](real-model.json)全部通过。复跑采用 `deploy/build_alert_manual_fixture.py` 生成夹具，运行 `deploy/verify_alert_manual_joint.py <jar> <fixture> --real-model` 并将输出保存为新目录的 real-model.json，再执行 `python deploy/check_incident_recall_model.py <目录> --require-model-choice`。离线运行 `python deploy/test_registry_recall_score.py` 可检查历史兼容和错误版本拒绝。未启用定时外部模型调用。

## 通知与自然事故

飞书只向已配置测试群发送一条标有“验收”的消息，平台返回 code 0，消息 ID 的 SHA-256 为 `86a3995e9ce519d94303dc10eaca095bf7dbec84068486c58f34529f80ca8d9a`。通过单次 API 发送，临时长连接仅核对群和回复父消息，常驻机器人始终关闭。群历史和已读查询均返回 99991672。用户随后确认已回复，真人收件与回复按用户反馈记为通过。机器人接收并关联原消息仍待验证。

按北京时间，消息于 2026-12-22 23:52:10 发出，临时监听于 2026-12-23 00:12:20 左右结束。仅当发送者为用户、测试群匹配且 parent_id 等于原消息 ID 时才记录回执。监听期间未记录匹配项，未保存其他入站事件，无法据此判断用户回复时间或未匹配原因。00:14:01 复查该时段至复查时的群历史，应用认证成功，消息查询仍返回 99991672。后续需在可读取群历史时核对 parent_id 或 root_id 与原消息的关系。未追加发送消息。

常驻 incident_scope 共 29 条，均为演练记录，非演练事件、关联成员和人工历史记录均为 0。已有[跨服务演练](../20261222-asset-probe/summary.md)和隔离回放保留。自然关联、独立恢复、真实通知到人工纠正再到下一次自然召回尚无完整样本。等待常驻真实事件期间不制造故障、不补发历史消息。此前记录中的 PostgreSQL 官方资料动态召回率、长期成本和异常链路等专项仍按原范围跟踪。
