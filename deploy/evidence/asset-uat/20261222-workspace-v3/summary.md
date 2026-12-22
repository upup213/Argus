# 2026-12-22 工作台第三轮联合验收

应用源码 `d0c23c10588f55abcd1dd35697cc6c31ff164fa4`，独立工作树打包。常驻压测机容器与宿主机 JAR SHA-256 均为 `28e6737cb10cc4b05db77414c43541d7ebd10dc2a4eba5bbe542611fd8a08113`。后续监控模板、回归测试和文档单独提交。

## 验证范围

| 场景 | 实测结果 |
| --- | --- |
| 构建 | 前端类型检查、构建、模拟浏览器通过。Maven 237 项，215 通过，22 跳过。另跑 PostgreSQL 16 的 AssetsTest 和 WorkspacePostgresTest 共 3 项通过。 |
| 策略 | 隔离管理员可读写，普通用户访问账号列表返回 403。撤销并恢复写权限，验证拒绝写者接口。禁止选 Ollama 调查，过期策略写入返回 409。 |
| 调用顺序 | 补测 AlertReliabilityTest 共 4 项通过。回环 HTTP 端点依次收到 primary、切换后的 backup 调查和 local 简报。真实调用见下方补测。JaCoCo 提示历史执行数据与部分类不匹配，不据此报告覆盖率。 |
| 调查 | Chrome 普通聊天及 SSE 指定部署查询均取到真实样本。追问「刚才那个实例过去十分钟有没有掉线？」显示 MODEL +5 ms、PROMETHEUS +1423 ms 并返回样本。此处验证模型指代和指标取证，未触发完整告警调查。 |
| 经验 | 隔离事件通过 HTTP 完成确认、纠正、撤销。自审 403，重复审批 409。Chrome 两个账号提交并批准后可见新根因。 |
| 知识 | HTTP 手册两版发布、读取、检索通过。模拟 Git 导出包提交、批准和 9981 查询通过。Chrome 新建并发布手册、查询错误码通过。本轮没有拉取 Git 仓库。 |
| 共享上传 | Chrome 上传合成 Markdown 后使用返回的 taskId 查询，RUNNING → SUCCESS。使用压测机配置的云端 Milvus 独立集合，验前不存在，验后删除并确认不存在。 |
| 常驻换版 | 队列待处理为零，29 条事件的 ID、状态、重复数、分析状态、尝试数及报告摘要前后一致。只读账号可见 12 项资产、10 条事件、9 份报告，抽查 44 步记录，越权环境返回 403。Chrome 验证加密存档刷新恢复。 |

## 同一 JAR 的真实供应商补测

使用 [WorkspaceProviderProbe](../../../WorkspaceProviderProbe.java) 和上述固定 JAR 解包得到的 BOOT-INF/classes 与 BOOT-INF/lib/*，通过 JDK 17 编译运行，环境变量为 DASHSCOPE_API_KEY 和 DEEPSEEK_API_KEY。唯一参数传入 SSH 转发至隔离 Ollama 的回环 /api/chat 地址。仅发送合成指令，使用内存策略存储和轨迹收集，调用实际 configure 及路由代码。管理页面、PostgreSQL 策略持久化和供应商调用分层验证。

- 首选 primary 时 qwen-plus 调查返回 ACTIVE，1166 ms。
- 切换 backup 后 deepseek-flash 调查返回 ACTIVE，659 ms。
- 简报首选 ollama，压测机 qwen2.5:0.5b 返回有效简报，2042 ms。三次均为第一轮 success，进程退出码 0。转发线程在结束时出现连接重置，已核对服务端 POST /api/chat 返回 200 和三项成功断言。临时 Ollama 容器及匿名卷已删除。

## 复验与回退

1. 按 [管理配置](../../../../frontend/README.md#工作台管理) 准备隔离 PostgreSQL、独立集合、管理员和两个同环境写入账号。使用合成知识，不发送通知。配置单行日志 logging.pattern.level=%5p 和 argus.observability.request-evidence=true。
2. 核对 Prometheus 的 seckill-01 具有 argus_env=verified-51。首次调查缺少该标签，已在常驻配置补齐并热加载，5 个采集目标在线。其他环境须按绑定修改标签。
3. 按表中场景复验。常驻只读资产问题「秒杀系统部署在哪？」普通与 SSE 分别对应 c5b69082-5a6d-40fc-b220-af7e42c9be3d、a05b335b-4565-4347-9784-ab37bc03cb27，均只有一条 COMPLETE，五类调用均为零，SSE 标为异步。
4. 应用、配置和数据库备份位于 /opt/argus/releases/20261222-220708，监控备份位于 /opt/argus/releases/20261222-220208-monitor。回退前先核对静态授权和新增数据，详见管理配置。临时应用、库、网络、集合及上传目录均已清理。

常驻沿用原账号和模型配置，未指定管理员，未开启多供应商切换。未压测、未注入业务故障、未发送外部通知。
