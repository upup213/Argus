# 2026-12-18 托管手册与告警回放

## 本地隔离验证

- HTTP 回归 49 项通过。无故障注入模式跳过 DB-07。KB-01 增加版本历史分页、范围、作者、时间及草稿正文保护断言。逐项结果见 [http-cases.json](http-cases.json)，请求证据见 [requests.jsonl](requests.jsonl)。
- Maven 12 个测试方法通过，包含 HTTP 验收驱动、计划编排、手册工具和 Worker 回放。回放使用真实 PostgreSQL、Webhook 服务、Worker 和 Supervisor，模型与回环指标响应使用合成数据。
- 最初的回放发现 Worker 已持久化手册版本引用，Planner 实际收到的候选选择提示却缺少摘录。修复后，有绑定事件的 Planner 只收到当前版，未绑定事件没有收到手册内容。两条路径分别向回环指标服务执行两次查询，分析报告来自其采样结果且未引用手册测试标记。相同指纹和起始时间的恢复发送到原事件，恢复后保留报告。
- [local-replay.log](local-replay.log) 记录相同事件 ID 的 firing、手册引用、分析成功和 resolved。回放使用独立测试库及同步执行器替身。

## AGENT_IP 隔离回放

- [首轮真实模型证据](remote-replay.json)覆盖绑定与无绑定，输入是合成告警及手册。绑定事件引用 `http-replay@2#0`，关掉绑定后另一事件记录 `unbound`。两次真实分析均成功，分别按原事件 ID 恢复。
- 首轮脚本清理部分误用了用例名作为容器名，数据库仍有连接，首轮综合结果保留为失败。随后对本轮命名的隔离容器和数据库执行清理，见[清理核验](remote-cleanup.json)。正式 5.1 的 JAR 摘要在操作前后相同，未改动回滚资源。
- [含管理页的候选完整重跑](remote-final.json)通过。两条事件各有一条采集终态，每条记录模型 5、Planner 5、Executor 10、Prometheus 3、Loki 1。两条告警分析成功并恢复到原事件，候选容器、数据库和上传 JAR 已清理，正式 JAR 摘要仍相同。

## 管理页面

Chrome 在本机完整应用和专用测试库上验证草稿保存、发布、版本对照、正文作为纯文本显示、复制编辑、回滚、撤回、只读用户拒绝及环境校验。见[浏览器结果](manual-browser-result.json)。本次页面验收使用合成手册。

Git 导入使用实际的临时 Git 仓库和完整应用。验收覆盖从指定提交导入、忽略工作区修改、只读身份拒绝、草稿不可见、代数冲突及路径约束。见[首轮 Git 导入](manual-git-result.json)。后续加入 Git 来源持久化，再次通过全流程，验证来源只对授权写入者可见，非法路径不会添加版本。见[来源记录验收](manual-git-provenance-result.json)。

## 构建

首轮隔离候选 JAR 的 SHA-256 为 `7607ae0b32ef2dd2e30b62f859ddfec7d5b8b04aec1fbba7450130b10298bf15`。加入手册管理页后的 JAR 为 `3775426112f42b0eb162743593a8a85cc65cca2f9b645e32db4d1eab0c9bb333`。请求计数采集使用单行级别格式 `logging.pattern.level=%5p`。

随后加入 Git 来源存储的本地 JAR 为 `24b5712946b1613ae6cb00e0efc9dd77005c0a28829b81f9b4badf54bdb56cf0`。此版本在全新本地数据库上通过完整应用与浏览器验收，另有 18 个 Maven 测试方法及 [49 项 HTTP 回归](git-provenance-regression/http-cases.json)通过。HTTP 驱动使用无故障注入模式。AGENT_IP 的真实模型证据对应前一个候选。
