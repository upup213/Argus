# 2026-12-22 告警可靠性联验

压测机常驻应用已升级，健康 UP，重启计数 0。默认保留原调查模式，未启用自动分组和跨云发送。飞书关闭，未进行负载测试，未向常驻应用注入故障。隔离容器、临时数据库、网络和远端临时目录已清理。

## 固定候选

- 提交 `d854946bf83f464e6608b31e302215376c4a8992`。前一提交新增测试误用了 try-with-resources，已改为显式关闭并重新导出源码。
- `git archive --format=tar HEAD src pom.xml docker-compose.yml deploy/verify_alert_burst.py deploy/pg16_boot_fixture.py` 对应 tar SHA-256 为 `04615211b08dc7f1e8619eb14f3afca3ee77489acec0d22bc4ba417c728c8332`。复现时将 HEAD 换为上述提交。
- 新目录 Java 17 执行 `mvn -B package`，通过 213，跳过 12，失败和错误 0。包含压测机临时 PostgreSQL 16 的 9 项测试。未执行本版 verify 覆盖率门禁。[构建摘要](build.txt)
- JAR SHA-256 为 `721e632164ec619831e752b8f5a96781fd3c4b44e0cdf3a998bc1827cbed12fc`。上传时复用旧包内相同依赖，重建后校验整包，运行容器内再次核对。

## 实测结果

| 范围 | 结果 |
|---|---|
| PostgreSQL 并发与租约 | 10 路并发重复投递只建一条记录。4 条相关告警并发领取一个组，优先 critical。主告警恢复且租约到期后，余下 3 条接管成功。不同键和超窗告警独立。 |
| [隔离应用记录](isolated.log) | Redis、HTTP 5xx、线程池、日志异常共用合成 symptom，另有 2 个独立故障。6 条新事件、4 次重复、3 组，两个组同时运行且仍有积压。指标和日志各读 3 次，备用 API 成功 3 次。4 条恢复沿用原 ID，repeatCount 均为 3。 |
| 事件审计 | 3 条 AUTO_GROUP、3 条共享轨迹、4 条完成。旧版本 SPLIT 返回 409，正确版本拆分后成员成为独立事件。 |
| 降级 | 隔离网络内主端返回 401，备用端成功或返回 503。代理向真实 Ollama qwen2.5:0.5b 转发一次简报请求，报告带降级标记。主备与指标、日志均为 HTTP 测试端，采样为空。未验证真实故障定位质量。 |
| 重试 | 三层不可用后两个事件进入 retry，最老等待值大于零。上限设为 2，间隔 32 秒。为错开两种结果，隔离库将恢复组的下一次执行推迟到 66 秒。一个事件进入 dead 并保留原因，另一个恢复后同 ID 自动重试，仅一次保存。最终 pending、running、retry 均为 0。 |
| [真实云路由](cloud.txt) | 本机从相同 JAR 提取类与依赖，单独运行 [探针](../../../AlertCloudProbe.java)。Qwen 主端成功。回环 401 后真实 DeepSeek 备用端成功。只发送合成事件，未上传业务数据。探针不写数据库，未验证真实双云与 Ollama 连续端到端切换。 |
| [常驻冒烟](resident.log) | 仅重建 app，19 条告警的 ID、状态、重复次数、分析状态、尝试次数和报告摘要一致。队列指标可读。普通聊天及 SSE 命中资产，终态各一条，五个入口均为 0。日志配置 logging.pattern.level=%5p，argus.observability.request-evidence=true。 |

## 复现与运行边界

1. 在独立 Docker 主机准备 PostgreSQL 16 Alpine、Java 17 JRE、Python 3.12 Alpine 和临时 Ollama，后者预装 qwen2.5:0.5b。将候选命名为 candidate.jar，放在 [验收脚本](../../../verify_alert_burst.py) 与 pg16_boot_fixture.py 同目录，执行 `python3 verify_alert_burst.py <临时Ollama容器名>`。使用随机测试库和内部网络，不发布端口。脚本结束后删除自行创建的临时 Ollama。
2. `ALERT_ANALYSIS_CORRELATION=true` 开启待领取事件合组。默认等待 5 秒，按主事件开始时间前后 90 秒、每组最多 100 条。要求服务、环境、实例明确，symptom 或 correlation_id 一致，且 job、版本、演练、业务追踪等范围一致。Alertmanager 分组标签用于冲突检查。缺失范围、共享部署模式、已领取后到达的事件不自动合组。没有跨服务拓扑推断。分析回写各成员，证据由 leader 轨迹引用。人工 MERGE 与自动分组分别审计。
3. `ALERT_ANALYSIS_PARALLELISM` 默认 2，每实例 1 至 16。队列留在数据库。优先等待超过 5 分钟的任务，再按严重程度与时间顺序领取。指标为事件数，leaders 表示运行组数。
4. 事件模式下启用 `ALERTING_ANALYSIS_EVENT_ONLY=true` 和 `ALERTING_ANALYSIS_FAILOVER=true`。默认主端 Qwen 使用 DASHSCOPE_API_KEY。另设 ALERTING_ANALYSIS_BACKUPURL、BACKUPMODEL、BACKUPKEY 和 OLLAMAURL、OLLAMAMODEL（均带 ALERTING_ANALYSIS_ 前缀）。备用端填完整 HTTPS Chat Completions 地址，Ollama 填内网 /api/chat 地址。备用端会收到事件上下文，启用前确认数据范围。模型调用共用 90 秒预算，传输或服务临时错误最多追加一次，凭据错误直接切换，故障冷却 30 秒。取证时间另计。
5. 开启 ALERT_ANALYSIS_INVESTIGATE 后，切换模式对 seckill 固定读取 UP 和错误日志统计，Ollama 只收摘要，不执行工具。关闭切换可保留原调查决策。Supervisor 和共享部署调查尚未接入此路由。
6. [独立监控规则](../../../alerting/argus-worker.rules.yml) 在压测机 promtool 校验通过 3 条。需为 job=argus-worker 配置带 X-API-Key 的 /actuator/prometheus 抓取，并将 component=argus-worker 路由到独立接收器。本轮未接通通知。不能将规则回送本应用。
7. 上版包、配置与 PostgreSQL 自定义格式备份位于 /opt/argus/releases/20261222-174003。回退前停领任务并排空组租约，旧 Worker 不理解共享分析，旧版也不会识别 AUTO_GROUP 的业务语义。恢复数据库前保留增量。本轮未实做回退。
