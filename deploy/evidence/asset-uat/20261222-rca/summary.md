# Argus Web 自主调查与 Ask 联合验收

2026-12-22 · 候选提交 `24ba416c2378780fcd410b980f4d8b22d765ea55`。本轮范围为 Web 普通聊天、SSE、工作台和只读取证。压测机独立实例使用 PostgreSQL 16、12 项授权资产、真实 DashScope 模型、Prometheus 和 Loki。关联及独立事件由隔离数据库中的测试记录构造，未向业务系统注入故障。没有发送外部通知。

## 验收证据

[构建摘要](build.txt) · [接口回放](api.txt) · [请求终态](requests.csv) · [Chrome](browser.txt) · [HTTP 回归](http.csv)

使用独立工作树执行 Maven clean package -DskipTests，另在同一源码版本运行完整 Maven test。源码清单摘要来自 git ls-tree -r 24ba416 -- pom.xml src frontend 的原始输出。上传后逐字节校验 JAR。独立实例与常驻实例分开记录。

| 场景 | 实际观察 | 请求 ID 前八位 |
| --- | --- | --- |
| 普通、SSE 先查部署再查原因，无告警 | 两端均无提问，各调用 Planner 4、Executor 6、Prometheus 2、Loki 1 次 | 006bb72e、a21c7a0f |
| 方法咨询、状态查询 | 咨询无现场调用，状态只查 Prometheus | 59d25a44、38bbdbbb |
| 秒杀和 Redis 的关联事件 | 保留两个事件 ID，核实两个部署，零提问，未认定共同根因 | 5af20696 |
| 两起独立事件 | SSE 发出一次 ask 和 done，续答用普通聊天，沿用任务 ID 和原窗口 | f0b1834a、538530ac |
| 目标未知、没有可信候选 | 不编造选项，手填 Redis 部署后取得真实指标，列明无日志绑定 | f7fcefd0、f57dc233 |
| 同一问题并发提交 | 两路请求只有一路进入调查 | 941f9449、de0ff63b |
| 账号、会话、环境、版本、选项不匹配 | 全部未执行模型和工具 | 87b02e3a 至 5bbd7599 |
| Chrome 选择、刷新续答、手动补充、双击 | 普通和 SSE 均只执行一次。刷新前主动开启加密历史，重连后恢复 | 867cf9e7、b134f775 |
| Chrome 取消、撤权、过期 | 三次续答现场和模型调用均为零 | 92834baa、3a66e1a2、c01a942b |
| 不确定 | 已知部署只查该部署，不绑定某起事件。没有可靠目标则停止 | 39beafd7、2cbd0fd4 |
| 模型尝试追问根因或让人选工具 | 拦截器单测注入不合规输出，验证继续合法取证。该分支使用脚本模型 | PlanCaptureInterceptorTest |

34 个专用 API 请求逐一对照前端步骤与服务端五类计数。归档的 57 条唯一终态另含浏览器请求和一次准备检查。调用次数表示入口命中，不能等同于模型计费请求数。首次浏览器脚本在页面释放 SSE reader 后偶发无法读取响应，已改为读取响应副本并同时统计发包次数和服务端终态。

## 复现与约束

1. 在独立实例开启 alerting.enabled、argus.chat.model-intent、argus.observability.request-evidence，日志设 logging.pattern.level=%5p。配置有对应环境及 investigate 权限的隔离账号，禁用自动分析和飞书。选 verified-51，确认资产、指标策略及日志源已绑定。
2. 同一会话先问“秒杀系统部署在哪？”，再问“帮我查这次连接超时的原因”。默认窗口 15 分钟，支持明确指定 1 到 60 分钟。普通与 SSE 均应查现场。咨询用“秒杀连接池满了怎么排查？”，状态用“看它最近十分钟的状态”。
3. [接口脚本](../../../verify_investigation.py) 仅用于隔离目录 catalog.随机后缀 下的独立 ws-后缀 容器。按脚本头部准备 lab.json，设置 ARGUS_ISOLATED_FIXTURE=true 后运行。脚本写入隔离事件、调整临时账号权限并恢复，按顺序验证无告警、关联和独立事件，最后保留独立事件供 Chrome 选择。
4. [浏览器脚本](../../../verify_investigation.cjs) 使用同一隔离开关和本地转发端口。标准输入首行传入数组 [API 密钥, 临时账号令牌映射]。无告警时指定 single 参数，独立事件时省略。额外 expiry 模式在输出 EXPIRE 和任务 ID 后等待测试端将该隔离任务的 expires_at 调至过去，再由标准输入写入 expired。测试端禁止记录密钥。
5. 普通响应读取 data.ask，SSE 读取 ask 事件的 data。续答提交相同 id、非空 question、reply 对象。reply 携带 taskId、questionId、revision、environment、action 和 value。action 支持 select、supplement、unsure、cancel。补充仅接收服务名、部署 ID 或事件 UUID，不执行补充文字中的指令。

服务端只允许对部署或事件单选澄清。先查会话、授权资产、告警和直接依赖，保存候选快照、时间窗和取证预算。仅按已记录的同一事件关系、120 秒内、同部署或直接依赖联合取证，最多调查三个部署，共用 60 秒预算。没有匹配策略时明确说明证据缺口。超过 100 条窗口事件时保守停止，不推断目标。等待问题保留 15 分钟，含原始问题和必要上下文，定时清理，续答成功领取时原子删除。重复提交不会重复执行，领取后进程异常退出需要重新发起调查。

升级仅新增 web_investigation_wait 表和过期时间索引。回退时恢复备份 JAR 和配置，保留新表可兼容旧版，旧版无法处理待续答任务。勿用历史全库备份覆盖升级后的新增记录。

## 常驻部署

备份目录为 /opt/argus/releases/20261222-232920，包含切换前的应用、配置和数据库快照。常驻容器与本地 JAR SHA-256 一致。配置文件 assets-51.properties 已开启 argus.chat.model-intent=true。保留 29 条原告警，状态、次数、分析尝试及报告摘要在换版前后相同。没有调整常驻账号权限。普通、SSE 两个入口的只读账号均在分类后被拒绝，Planner、Executor、Prometheus 和 Loki 均为零。需要指定有调查权限的账号才能在常驻应用复验正向调查。

后端 PostgreSQL 16 回归共 242 项，236 项通过，6 项跳过，0 失败、0 错误。跳过的测试分别来自 DashScopeDocsTest、OfficialDocsSearchToolTest、ManualVectorsTest、IndexForEvalTest、RetrievalEvalTest、ChunkDumpTest。本轮未声称覆盖这些可选评测。另有 HTTP 内部验收 49 项通过。

[常驻换版与请求记录](standing.txt) 包含换版后的两条权限拒绝终态和真实 Chrome 的两条资产查询终态。常驻 Chrome 重连后成功恢复加密历史。应用健康为 UP，5 个抓取目标在线，13 条监控规则健康，活跃告警及待处理积压均为零，Loki 就绪。29 条告警均已恢复，其中 26 条分析成功。
