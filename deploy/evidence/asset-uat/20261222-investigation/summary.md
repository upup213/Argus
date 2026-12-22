# 2026-12-22 自主调查容灾与跨服务关联验收

## 结果

固定提交 `c8849178fb6f1f568f09f809a8653eb7a2f11811`，源码归档 SHA-256 为 `1531018fdfec3f50c70fe88c6b73f9d4df01c52ef9f53b69dbfbb74d1094a897`。压测机常驻测试版已替换，容器内 JAR SHA-256 为 `554ad382206d8b8dd91bdf6fed35f76f46eab6ae5dc704db6c151416db72c227`。备份目录为 `/opt/argus/releases/20261222-181326`，含旧 JAR、配置和数据库转储。仅重建 app，沿用部署配置，未启用新的模型切换开关。飞书关闭。临时容器、网络和远端验收目录已清理。

- [构建与调查回放](build.txt) 共 227 项，通过 217 项，跳过 10 项，失败和错误均为 0。另在构建目录以相同 TEMP 执行 `mvn -B jacoco:check@check`，service、agent.tool 两个包满足原有 70% 指令门槛。该门槛未覆盖 alert 包。
- [隔离 HTTP 关联](dependencies.txt) 两个服务可双向查看同一条直接依赖，第三个服务不入选，跨环境访问被拒，合并记录为零。真实业务拓扑未验。常驻库只有一个服务、一个部署，无依赖边。19 条告警只有 11 条具有环境标签。
- [云探针](cloud.txt) 真实 Qwen 和 DeepSeek 分别完成合成报告和指定决策。主端拒绝由本机回环 HTTP 模拟。
- [本地简报回放](ollama.txt) 初版 ba4eddd 在云端耗尽后将异常当成无效决策，又触发额外取证，且代理误用字节串断言。修复后 Planner 立即停止。仅一次指标查询，返回 EMPTY，内部文档不可用。真实 Ollama 完成一次简报，保存成功且恢复沿用原事件。该用例验证无样本时的受限降级，未评价真实根因质量。主备模型与指标为 HTTP 替身，未启用 Loki。
- [常驻冒烟](resident.txt) 健康 UP，重启计数 0，原 19 条告警 ID、状态、尝试次数、重复次数与报告摘要一致。授权查询返回空建议，越权请求被拒。普通聊天、SSE 资产查询各一条终态，五类调用全为零。未进行压测、业务故障注入或外部通知。

## 使用方式

- 自主调查需要 `ALERTING_ANALYSIS_EVENT_ONLY=false`、`ALERTING_ANALYSIS_FAILOVER=true` 和 `ALERTING_ANALYSIS_INVESTIGATIONFAILOVER=true`。两个切换开关默认关闭。备用端沿用 `ALERTING_ANALYSIS_BACKUPURL`、`ALERTING_ANALYSIS_BACKUPMODEL`、`ALERTING_ANALYSIS_BACKUPKEY`，本地端沿用 `ALERTING_ANALYSIS_OLLAMAURL`、`ALERTING_ANALYSIS_OLLAMAMODEL`。通过受控环境注入密钥。启用前确认备用端获准处理与主端相同的调查消息、工具参数及返回内容。
- Worker 从本次分析开始计时，取配置的模型预算与 60 秒中的较小值。编排等待和后续模型请求使用剩余时间。配置本地端时，每轮云调用为本地简报预留当时余额的四分之一。超时取消不能保证已发出的外部请求立即停止。切换只重送当前模型轮次，工具执行仍由原有计划校验、授权和去重控制。调查失败后的队列重试仍可能重新采样。
- 云端耗尽时，普通调查必须已有工具记录且通过原证据校验，才允许本地模型根据统计写标记简报。缺少必需的查询记录则保留失败重试，空结果可以作为取证限制写入报告。共享部署只准固定授权查询与固定报告，原本无需调用模型。普通聊天和 SSE 的模型配置未改。
- 新增 `GET /api/incidents/{id}/dependencies?environment={env}`，传应用 API Key 和已有资产读权限的 X-Asset-User、X-Asset-Token。返回 data 数组。以指定事件为锚，检查同环境、同演练状态、不同事件组的前后 90 秒内最近 32 条候选，最多返回 5 个组。offsetMillis 为候选相对锚点时间，方向按 sourceService → targetService 表示依赖方向，与先后顺序独立。
- 两个时间点的 job、instance 均须唯一对应有效部署。若显式 service 与资产服务 ID 不同、环境冲突、部署或主机或依赖修订变化，跳过候选。仅采纳直接依赖。告警密集时可能遗漏更远候选。无自动合并、根因判定、额外现场查询或通知。
- 回退可先关闭调查切换开关并重建 app。本次无表结构变更，旧包读得到已有报告，缺少新增接口和切换逻辑。恢复备份 JAR 前核对 Compose 配置及当前任务状态，不覆盖新增事件。

## 复验方法

1. 用指定提交执行 `git archive --format=tar -o src.tar <commit> pom.xml src`，在空目录展开。使用 Java 17 和独立 PostgreSQL 16。令 ARGUS_ALERT_LEASE_TEST_JDBC 指向 127.0.0.1 上的 argus_alert_lease_test 并设置 ARGUS_ALERT_LEASE_TEST_PASSWORD，用户 argus。ARGUS_REPLAY_JDBC 指向 localhost 上的空库 argus_replay_session，用户 argustest，仅隔离测试网络可访问。执行 `mvn -B package`。
2. 检查 AlertManualReplayTest 中主端首次成功、第二轮 HTTP 401、备用端收到 PENDING 记录、总共两次指标查询及 resolved 关联。AutomaticDeploymentReplayTest 验证未授权与已授权共享调查。两者均使用 HTTP 遥测替身。AlertReliabilityTest 验证工具协议、冷却、过期预算、本地输入隔离。AlertEventLeasePostgresTest 使用合成历史资产和告警，验证方向、窗口、越权、跨环境、演练、歧义、依赖变更以及不写组关系。
3. 可选付费探针 [AlertCloudProbe.java](../../../AlertCloudProbe.java) 仅使用合成输入。解包候选，以 BOOT-INF/classes、BOOT-INF/lib/* 和探针编译目录组成 classpath，注入 DASHSCOPE_API_KEY 与 DEEPSEEK_API_KEY 后运行 org.example.alert.AlertCloudProbe。主端失败由回环 401 模拟。探针先请求报告，再请求单次调查决策，备用端决策复用冷却状态。

4. 在具备 PostgreSQL 16 Alpine、Java 17 JRE、Python 3.12 Alpine 镜像的压测机，将 [依赖验收脚本](../../../verify_incident_dependencies.py)、[调查验收脚本](../../../verify_alert_burst.py)、pg16_boot_fixture.py 和 candidate.jar 放在独立临时目录。运行 `python3 verify_incident_dependencies.py`。它通过 HTTP 保存主机、三个服务、三个部署和一条依赖，再投递三条合成告警。
5. 用已预装 qwen2.5:0.5b 的临时 Ollama 容器运行 `python3 verify_alert_burst.py <容器名> --agent`。主端首次选择 PENDING，第二轮返回 401，备用端两次返回 503。通过回环代理验证本地请求不含工具、实例或 Authorization。测试端与数据库均独立，飞书关闭。
