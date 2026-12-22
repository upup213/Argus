# 秒杀服务告警验证

2026-12-16，上海时间。压测机 /opt/argus 部署 Docker Compose，业务机沿用现有应用指标端点。Prometheus 每 10 秒抓取一次，每 5 秒评估。最初的常驻规则 SeckillScrapeFailed 在连续 1 分钟无法抓取时报警。它不能证明业务不可用。应用及 Prometheus 仅绑定宿主机回环地址，数据库、Alertmanager 仅在容器网络内。

## 实测结果

| 事件 | 结果 |
|---|---|
| ArgusPipelineDrill 292abae7-f5ea-42c9-bff8-972e9f5a26bf | 正常 up=1 的限时规则。重放返回 duplicates=1。原多 Agent 第一次 REPORT_EMPTY，切换事件模式并重建应用后，数据库任务第二次执行成功，最终 resolved。 |
| SeckillHealthTrafficDrill cbafc222-8df6-4535-8712-4177f5ea3dd5 | 19:53:59.803 触发，19:54:01.836 入库，19:54:14.447 首次分析完成，19:54:29.803 恢复，19:54:31.812 收到恢复。 |

从压测机串行 GET /actuator/health 16 次，间隔 0.5 秒，全部 HTTP 200。演练表达式如下，设置 drill=true 并在注解中携带阈值、窗口、实际值和演练范围。

```promql
sum by(instance,job) (increase(http_server_requests_seconds_count{job="seckill",uri="/actuator/health"}[40s])) > 10
```

窗口估算值约 25.33，含原有健康检查和 Prometheus 外推。两条临时规则均已移除。无令牌 POST 返回 401，带应用密钥查询事件返回 200。[模型原始报告](drill-report.md) 保留触发时状态，恢复状态以事件记录为准。

## 复现运行环境

当前 Compose 包含会话 Redis。Redis 只接入内部 `session` 网络，不发布宿主端口，使用 `sessions` 卷保存 AOF。应用等待 Redis 和 PostgreSQL 健康后启动，并启用 Redis 健康指标。部署目录的 `.env` 必须设置独立随机的 `ARGUS_SESSION_REDIS_PASSWORD`，文件权限保持 600。不要把密码放进命令参数、日志或验收报告。保留既有 `COMPOSE_FILE` 和日志接入配置。检查配置时用 `docker compose config --quiet`，避免打印展开后的值。

- 在受限目录放置本目录的 YAML，将 SERVICE_HOST 替换为业务机地址，将 Maven 打包的可执行 Jar 复制为 app.jar。两个 yml 配置和规则需容器可读。
- db.env 设置 POSTGRES_USER=argus 和独立随机 POSTGRES_PASSWORD。token 文件存放独立随机令牌，属主 UID 65534、组 ID 65534、权限 600，以便非 root Alertmanager 读取。两个 env 文件权限 600。
- app.env 配置 DASHSCOPE_API_KEY、APP_API_KEY、ALERT_WEBHOOK_TOKEN（与 token 一致）、ALERT_DATABASE_PASSWORD（与数据库一致），并加入以下配置。
```dotenv
ALERT_DATABASE_USERNAME=argus
ALERT_DATABASE_URL=jdbc:postgresql://db:5432/argus
ALERTING_ENABLED=true
ALERT_ANALYSIS_ENABLED=true
JAVA_TOOL_OPTIONS=-Dalerting.analysis.event-only=true
SPRING_MAIN_LAZY_INITIALIZATION=true
SPRING_AI_MCP_CLIENT_ENABLED=false
MCP_TENCENT_CLS_SSE_ENDPOINT=/disabled
PROMETHEUS_BASE_URL=http://prometheus:9090
```

执行 docker compose up -d。事件模式仅根据 webhook 内容生成初判，需将指标值放入 annotations。当前未验证多 Agent 稳定生成报告、日志关联、知识库、Bot 通知或故障记忆。禁止将运行凭据提交到仓库。

### 已有压测机切换

2026-12-18 压测机切换完成。现有安装通过 `session-managed.yaml` 增量覆盖启用会话 Redis，保留原 Compose 基础文件及日志、验收资产覆盖文件。新装环境直接使用本目录新版 `compose.yaml`。同一安装使用其中一种来源，避免重复维护。详见 [发布与测试交接](../evidence/asset-uat/20261218-session-rollout.md)。

验收时临时添加的 `argus-session-redis` 由 Docker 单独管理。切换 Compose 前保留该容器、数据和旧配置作为回滚点。

1. 核实旧 Redis 的数据卷和会话数据库编号，备份配置和会话数据。若要保留会话，先将备份恢复到新卷并核对会话数量及 TTL。空卷切换会丢失现有会话上下文，需在维护窗口明确接受。
2. 在原 Compose 项目及目录中应用增量。保留现有项目名、日志覆盖文件和 PostgreSQL 卷。检查宿主机覆盖配置以及 `JAVA_TOOL_OPTIONS` 中是否存在优先级更高的 Redis 连接或健康检查设置。
3. 用 `docker compose config --quiet` 检查合并配置。用 `docker compose up -d --wait redis` 先启动 Redis，确认健康、卷挂载和无端口发布。
4. 在维护窗口用 `docker compose up -d --no-deps app` 切换应用。复查健康接口、普通聊天、SSE 和告警事件读取。验收后再单独处理旧 Redis，不执行 `docker compose down -v`。
5. 若业务验证失败，恢复上一份 Compose 和应用配置，用原 Redis 重建应用，再复查聊天与 SSE。保留新卷以便排查。

## 2026-12-16 日志接入增量

上文为首次演练基线。当前 Worker 在轻量模式下也会先为 job=seckill 查询 Loki，窗口截至 startsAt 后 1 秒，回看 15 分钟，最多取 8 行，随告警发给模型。日志是外部输入，规则脱敏可能漏掉自定义格式。真实日志检索仅支持 seckill-app，腾讯 CLS 仍走独立 MCP 配置，线上关闭。

Agent 机在 /opt/argus/.env 设置 COMPOSE_FILE=compose.yaml:logs.yaml 和 INGEST_IP（内网地址），app.env 增加 ARGUS_LOGGING_PROVIDER=loki 与 ARGUS_LOGGING_LOKI_BASE_URL=http://loki:3100。Loki 内部访问，保留期 7 天。Nginx 仅代理推送路径，使用双向 TLS。两机 tls 目录各保留本机私钥和双方公开证书，服务器证书 SAN 包含内网地址。部署证书有效期一年，到期前需轮换。更新 Loki 容器 IP 后重新加载 Nginx。

业务机 /opt/argus-logs 下配置 config.alloy 与 tls，PUSH_URL 指向内网 HTTPS 9443 的 /loki/api/v1/push。Alloy v1.10.2 持久化 /var/lib/alloy，只读挂载 seckill-app 的 Docker LogPath 到 /logs/app-json.log。容器重建或文件轮转后需要重新挂载当前文件并验证采集。未挂载 Docker socket。

抽查 Docker 最后 10 行，按同一脱敏规则处理后时间戳与正文全部匹配。人工向 Webhook 发送两条演练事件并发送恢复，均为 resolved / succeeded。历史窗口 1a4c6ff9-e493-49fd-8162-e6fdefd98a45 返回 OK 8 行，当前窗口 2490b46c-1239-4f17-a288-a8748bc234bb 返回 EMPTY 0 行。未验证模型自主选择工具或新日志持续到达。

## 指标与日志联查

在 app.env 设置 ALERTING_ANALYSIS_INVESTIGATE=true 开启受限查询循环。保持轻量报告模式和 Loki 配置。查询固定 job=seckill，ARGUS_METRICS_INSTANCES 以逗号分隔，默认 seckill-01。工具使用命名模板，禁止模型传入自由查询语句。即时和历史查询分别走 query 和 query_range，历史查询最大一小时。告警诊断使用 startsAt 前 15 分钟，步长 15 秒。HTTP_RPS、HTTP_P99_SECONDS 聚合实例所有路由，不能代表单一业务端点。

最多三轮，首轮指标，后续根据结果选日志或指标。缺少日志时程序可补查，采集记录中 selector=model 表示模型选择，fallback 表示规则补查。60 秒为轮次间预算检查，不会中断正在执行的模型调用。报告附带摘要，不保留原始日志。分析成功只说明报告通过格式校验。

2026-12-16 上海时间 20:55:59.803，16 次串行只读请求均返回 200。临时健康检查规则触发 94b4707e-8fc3-4ee8-a7c5-fdbad3ff3020，模型第二次选取失败。修复后用相同时间和标签范围回放 Webhook，事件 21e63543-7093-4652-b7a5-74e87c771605。模型选择 HEALTH_REQUESTS_40S，返回 61 个样本，末值 14.6667，与 Prometheus 独立即时查询一致。随后模型选择 LOGS，Loki 返回 EMPTY。第三次响应不在候选列表，已记录 invalid-response 并停止追加查询。两条事件均 resolved / succeeded，临时规则已移除。本次没有验证同时存在异常指标和异常日志时的根因定位。

## Agent Loop 追踪

打开 [诊断时间线](trace.html) 查看两次 2026-12-16 的真实记录，或导入 GET /api/alerts/{eventId}/trace 返回的 JSON。接口沿用 X-API-Key，未携带密钥实测返回 401。控制台按 agentloop traceId=<事件 UUID> 查找。旧事件不回填，追踪步骤存在 PostgreSQL alert_trace_steps，随事件删除。每步记录开始或结果、耗时、工具来源和受限摘要，不存储原始模型输出、提示词和日志正文。

- traceId 等于 alert_events.id。不同投递的 requestId、工作任务 attempt 和轮次 round 用于区分同一事件的不同阶段。attempt=0 表示投递。MDC 在后台领取时恢复，Prometheus 和 Loki 请求带 X-Trace-Id。
- businessTraceId 为秒杀业务请求的独立标识。可选 annotations.businessTraceId 只接受 8 至 64 位字母、数字、下划线和连字符。Loki 过滤方括号中的 ID。聚合告警通常没有该字段，使用实例窗口查询，不能据此认定某一业务请求的因果关系。
- 健康检查演练 acb2cab2-5a33-4947-a551-41d7a64aa7ba 从 firing 到 resolved 共 20 条，分析 17051 ms，报告生成及校验 15646 ms，日志 EMPTY。回放 1d56be4c-db5c-49fa-9703-d82047142fa3 分析 18486 ms，报告 17566 ms，指定业务 ID 查询 EMPTY。两次均由模型选择两项指标，第三轮按规则补查日志。未观测到业务请求正向日志命中。
- 目前是应用内追踪，未接入跨进程分布式追踪后端。时间线中 analysis 包含子阶段，不应与子阶段累加。报告耗时包含模型请求、网络和格式校验，未拆分首字延迟和生成速度。

## Supervisor 回放

2026-12-16 常驻 Agent 的 app.env 已切换为 `JAVA_TOOL_OPTIONS=-Dalerting.analysis.event-only=false`。前文 true 为历史配置。自动告警跳过轻量调查，复用手动入口的 Supervisor 图。需要回到轻量模式时将该属性设为 true，保留 `ALERTING_ANALYSIS_INVESTIGATE=true`，待在途分析结束后在 /opt/argus 执行 `docker compose up -d --force-recreate app`，复查健康状态。

将 [回放记录](supervisor-trace.json) 导入 [诊断时间线](trace.html)。隔离库事件 2d318488-0095-43c4-b01e-afbeaa0951b8 回放历史健康检查告警，分析用时 13.041 秒。查询 seckill-01 的 HEALTH_REQUESTS_40S 用时 26 ms，61 个样本，末值 20。Loki 用时 20 ms，返回 0 行。系统以 evidence-only 报告列出事实，无法确认根因或排除故障。此次只回放触发，未回放恢复。

另一个历史窗口查到 12 条日志，但指标为空。仍需在同一窗口核对异常指标、错误日志和已知故障原因。常驻实例切换后健康状态 UP，Prometheus 抓取值 up=1，手动 /api/ai_ops 返回无活跃告警并以 done 结束。隔离容器已移除，保留回放数据库。

## 隔离故障验收

2026-12-16 在 Agent 主机使用独立的 Prometheus、Loki、Redis、应用容器与 PostgreSQL 库 argus_lab1216。测试应用与值守应用共用 Docker 网络和数据库服务器。未向秒杀服务发请求。测试程序直接发送 firing Webhook，未验证 Alertmanager 规则或恢复。

[故障发生器](fault_drill.py) 为本次实验记录，仅适用于对应实验环境。依赖 argus_default 网络、lab1216-{app,redis,loki} 容器、工作目录中的 token 和空闲端口。实验 Prometheus 每 2 秒抓取 172.18.0.1:19166/metrics，设置 job=seckill、instance=seckill-01。实验 Agent 必须指向隔离库、隔离 Prometheus 及 Loki。每轮使用全新数据源，避免固定请求 ID 串入旧日志。请求只发往 127.0.0.1:19167。程序将异常写入实验 Loki，同组重试复用同一关联 ID。

| 关联 ID | 故障注入 | 15 分钟窗口观测 | 日志 |
|---|---|---|---|
| lab1216a01 | 占用 SQLite 单连接池的唯一连接，等待 17 秒 | PENDING 峰值 1，末值 0 | 获取超时 1 条 |
| lab1216b02 | 空队列 BLPOP 等待 2 秒，客户端读取期限 250 ms | HTTP_5XX_RPS 峰值约 0.084 | Redis 读取超时 4 条 |
| lab1216c03 | 对非法数量字符串执行整数转换 | HTTP_5XX_RPS 峰值约 0.151 | ValueError 4 条 |

等待数由测试程序按 Hikari 指标名暴露。5xx 速率为整个实例的滑动窗口统计，包含前一组的请求，不能全部归因于指定请求。首轮三次均识别直接异常，但连接池报告错误宣称生产受影响，Redis 报告无依据推断性能退化。加入演练结论校验与证据范围提示。文本校验仅覆盖部分措辞，不能保证语义正确。

第二轮复测中，参数异常报告遗漏了 4 条日志里的 ValueError。第三轮将最多三种匹配到的异常类型传给 Planner，并要求自动报告引用至少一种。传递的摘要不包含原始日志正文。异常类型属于文本匹配结果，未涵盖全部异常格式，引用名称也不等于已验证因果关系。

第三轮执行记录可导入 [诊断时间线](trace.html)，原始模型报告位于各 JSON 的 report 字段。

- [Http5xxRateHigh-lab1216b02](Http5xxRateHigh-lab1216b02.json)，分析耗时 22142 ms。
- [Http5xxRateHigh-lab1216c03](Http5xxRateHigh-lab1216c03.json)，分析耗时 24176 ms。
- [PoolPendingHigh-lab1216a01](PoolPendingHigh-lab1216a01.json)，分析耗时 21522 ms。

第三轮后已切换常驻应用，原版本备份为 /opt/argus/before-fault1216.jar。实验容器已移除。注意报告中的“唯一”或“直接导致”仍需独立核实，聚合速率不能证明单请求因果关系。

## 2026-12-17 订单查询演练

常驻配置见 rules.yml，共 8 条。除抓取失败外，监控应用环境 CPU、应用磁盘剩余空间、G1 堆占用、Hikari 等待、Lettuce 非 INFO 命令平均完成时间、业务 5xx 比例和 P99。HTTP 统计限 /api/ 且排除管理接口，近一分钟平均至少 2 次/秒。阈值为初值。宿主机可用内存与 Redis 服务端指标仍需独立采集。

仅在测试环境临时加载 order-drill.yml，保留所有常驻规则。确认测试用户 1003 查询 ARGUS-DRILL-000 返回 HTTP 404 和业务码 40400 后，用 BASE_URL 指向被测应用，运行 k6 run order-drill.js。脚本不重置库存，不提交订单。预期以外的响应达到 1% 或 P95 达到 500 毫秒会触发中止检查。订单查询近一分钟速率超过 5 次/秒持续 10 秒触发演练。等待 resolved 送达后移除演练规则，复核常驻规则健康。

事件 f1c86246-425a-47e8-b8d5-d8ae7afc479d 在北京时间 15:46:38 触发，15:47:58 恢复。1602 次查询全部符合预期，P95 为 3.6 毫秒。分析窗口内订单速率峰值 11.88 次/秒。业务容器无新增日志。三种通知各发送一次。此次未验证正式阈值下的故障诊断。

## 2026-12-17 Hikari 等待告警验收

在业务机用同一应用镜像和独立 MySQL、Redis、RabbitMQ、Alloy 容器构造 pool-lab-01。仅复制表结构并新增测试用户。临时采集目标保留 drill 标签，仅参与 SeckillPoolWaiting 的求值，等待数大于 0 持续 30 秒。仅在隔离库中限时锁住订单表 78 秒，压测机 k6 只读查询不存在的订单，未执行下单。以下为北京时间。

| 事件 | 结果 |
|---|---|
| 5aeed617-894f-4c22-9293-65707daeeefb | 识别 SQLTransientConnectionException，但未查容量，报告误称整个窗口持续非零 |
| fbcf314a-0b32-4cad-ba5e-c518a14d737b | 漏查 MAX_POOL，报告校验未通过，恢复后分析 skipped |
| 44d14545-b050-452d-b847-8cb703f13696 | 16:13:24 触发，16:13:28、16:13:35、16:14:17 分别发送触发、分析和恢复消息，各一次 |

第三轮 34 VU，654 次请求，624 次服务端错误。15 分钟范围包含前两次演练，不能把峰值归属第三轮。窗口末值 PENDING 34、ACTIVE 30、MAX_POOL 30，Loki 返回 12 行，匹配 Hikari 获取连接超时。MySQL 独立核验有 30 会话处于 Waiting for table metadata lock，Agent 尚未直接查询数据库。恢复后等待数为 0，已移除临时实例、代理和采集配置。

本告警复用 Supervisor、计划解析、工具参数校验和 Executor，按固定顺序取证。明确超时特征命中时由程序生成证据报告。其他告警仍沿用原规划流程。增加实例需同步配置 ARGUS_LOGGING_INSTANCE 和 ARGUS_METRICS_INSTANCES，使用逗号分隔。
连接池诊断新增 [MySQL 只读快照和现场验收](database-diagnostics.md)。
