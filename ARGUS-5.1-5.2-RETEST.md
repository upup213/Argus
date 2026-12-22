# Argus 5.1 与 5.2 联合验收复测交接

原联合验收记录在 deploy/evidence/asset-uat/20261218-163443。5.2 的 12 项隔离功能通过记录保留，5.1 原 8 项复验通过记录保留。2026-12-18，E2E-05 和 REG-03 在 AGENT_IP 独立实例完整重跑后均由 BLOCKED 更新为 PASS，见[本轮定向复验报告](deploy/evidence/asset-uat/20261218-175019/summary.md)。真实告警正对照覆盖五个入口。普通聊天和 SSE 在独立查询及告警分析期间均取得唯一的五项零调用终态，告警分析成功并恢复到同一事件。正式远端仍运行原 5.1，临时资源已清理，回滚资源保留。本轮未发布。

## 候选与采集开关

发布候选为 target/argus-1.0-SNAPSHOT.jar。SHA-256 为 `03231b63aeeac4e9714ddd5c7487b63a5c715621ae25a928d5ceb70b3429e2a8`，另见 deploy/evidence/asset-uat/20261218-request-evidence/build.sha256。应用依旧报告 1.0-SNAPSHOT，须记录实际包摘要和工作区状态。

只在隔离实例设置 `ARGUS_OBSERVABILITY_REQUEST_EVIDENCE=true` 和 `LOGGING_LEVEL_ORG_EXAMPLE_COMMON=INFO`，默认关闭。日志类型为 `argus_request_evidence`，包含请求 ID、受控路径、路由、HTTP 状态、终态、SSE 工作者标记与五类显式计数。不写请求体、模型回答、查询表达式、日志正文、主机地址和凭据。每次请求使用不同的随机 X-Trace-Id，不把生产信息放进 ID。缺省或格式非法时使用响应回显的 ID。

证据采集实例还须显式设置 Spring Boot 属性 `logging.pattern.level=%5p`。使用容器环境变量时设置 `LOGGING_PATTERN_LEVEL: "%5p"`。该设置使级别字段保持单行。首轮候选默认格式在 Docker 日志中产生重复终态，因此首轮未签收。通过结论来自带单行配置的完整重跑，未对日志去重。候选默认格式未改动。后续若调整默认格式或日志采集配置，须用最终生效配置复验普通聊天、SSE 和告警运行期间的资产请求，在原始采集日志中确认每个请求 ID 恰好一条终态，并检查迟到调用。

- MODEL 记录普通聊天与调查使用的生成模型调用或流订阅，计数以应用侧调用为单位，不展开供应商内部重试。嵌入与本地规则路由不计入生成模型。
- PLANNER 与 EXECUTOR 计数在相应 Agent 的模型调度入口，含 Executor 程序生成工具调用的分支，不以是否调用供应商为条件。
- PROMETHEUS 记录实际发起的指标和告警查询，LOKI 记录实际发起的日志查询。被范围校验挡住的请求未向观测服务发出，不计为现场调用。
- 普通聊天同步完成后输出汇总。资产 SSE 同步完成鉴权和资产解析，发送阶段在受控工作线程中携带原上下文，Servlet 异步流结束后输出汇总。普通流式模型、工具、Supervisor 和调查线程池各自捕获或恢复作用域。
- 自动告警使用 `alert-<事件 UUID>-<分析尝试号>` 独立汇总，路径为 `alert-analysis`，`http_status=0` 表示非 HTTP 任务。事件查询和恢复以数据库或事件 API 为准，`outcome=RETURNED` 只表示分析方法已返回。
- 超时、错误、重复 ID 或同 ID 的 `argus_request_late_call` 不能用于证明零调用。汇总应与响应内容和完整 SSE 序列一起核对。

脱敏样例如下，计数为示例。告警行必须以实际复验结果为准。

~~~text
argus_request_evidence trace_id=uat-chat-001 path=/api/chat route=ASSET http_status=200 outcome=COMPLETE async_worker=false model=0 planner=0 executor=0 prometheus=0 loki=0
argus_request_evidence trace_id=uat-sse-002 path=/api/chat_stream route=ASSET http_status=200 outcome=COMPLETE async_worker=true model=0 planner=0 executor=0 prometheus=0 loki=0
argus_request_evidence trace_id=alert-00000000-0000-4000-8000-000000000001-1 path=alert-analysis route=ALERT http_status=0 outcome=RETURNED async_worker=false model=3 planner=3 executor=2 prometheus=1 loki=1
~~~

## 远端隔离复测

1. 在 HOST_AGENT 单独启动候选 JAR，使用独立库、会话存储、端口和测试身份。禁用飞书与正式记忆写入，保留原服务和回滚资源。使用已核实的 HOST_SERVICE 映射，只向隔离库登记资产。
2. **E2E-05** 对普通聊天和 SSE 分别请求“秒杀系统部署在哪？”，保留 HTTP 状态、响应回显 ID、预期资产、SSE 的 session/content/done。等待日志终态。每个请求恰有一条汇总，route=ASSET，outcome=COMPLETE，五项显式为 0。SSE 还须 async_worker=true。
3. **正对照** 使用既有隔离告警回放，启用调查和完整 Supervisor 路径。保留事件 ID 和尝试号。确认同一采集配置下真实回放对五类入口都出现非零计数，可用同轮多条隔离回放覆盖五类。单次回放未选择某个工具时，不把该入口记为正对照成功。本地脚本模型和回环观测服务仅验证探针，不能代替此条。
4. **REG-03** 在 firing 正在分析时分别发普通聊天和 SSE，记录发送前后同一告警仍处于 running 的时间和状态。按第 2 步验证两个资产请求均为零，告警计数留在独立事件 ID 下。等待正常分析后发送对应 resolved，核对恢复关联同一事件及既有阶段轨迹。不写正式库或正式记忆。
5. 留存原报告，另建本轮目录。没有终态汇总、正对照覆盖不足、回放未重叠或无法部署候选时，对相应用例保持 BLOCKED。

## 完整应用自动建表与兼容性

用 Java 17 和独立回环 PostgreSQL 预建两个空库 `argus_boot_fresh` 和 `argus_boot_upgrade`。只创建库和角色，不执行 SQL 文件。设置 JAVA_HOME，必要时通过 BOOTCHECK_PG_USER 和 BOOTCHECK_PG_PASSWORD 配置隔离连接。运行：

~~~text
python deploy/verify_asset_boot.py --old <5.1修复包路径> --new target/argus-1.0-SNAPSHOT.jar --pg-port <隔离端口>
~~~

脚本启用告警数据库、关闭 Worker 和外部通知，使用完整 JAR 的 Spring 自动初始化。验证空库首次及第二次启动、5.1 启动后写入资产和告警哨兵、候选升级并重复启动。数据库检查和记录通过真实 HTTP 执行。该脚本使用精简隔离配置和惰性初始化，显式保证 schema 初始化器仍在启动时运行。

回滚前冻结资产写入。5.1 无法反序列化已生效的 DEPENDENCY 版本。没有写入此类版本时，也应先在隔离副本验证回退；有新版依赖时使用部署前备份或经验证的兼容迁移，保留新增告警和审计。候选表可保留，禁止通过删库回滚。

## 回退演练结果

见[隔离回退演练](deploy/evidence/asset-uat/20261218-rollback/summary.md)。写入依赖前可切回 5.1 并读取旧资产和告警。依赖生效后直接切回 5.1 会使资产列表返回 HTTP 500，切回 5.2 后原库数据仍可读取。需要保留原库仅换包回退能力时，发布初期须暂停依赖生效写入。生产备份恢复和兼容迁移仍待验证。
