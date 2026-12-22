# Argus 第七阶段 · 全入口联合验收复验

## 准备

确认候选 JAR 的 SHA-256。用仓库中的测试源码执行 `mvn -q -Djacoco.skip=true test-compile`，再用 `python deploy/build_alert_manual_fixture.py target target/phase7-all-entry-fixture.zip` 生成测试包。生成脚本读取已有 Maven Surefire 报告。如果报告不存在，先运行 `mvn -q -Djacoco.skip=true test`。

在已预拉取 `postgres:16-alpine`、`prom/prometheus:v3.5.0`、`eclipse-temurin:17-jre`、`python:3.12-alpine` 的隔离主机上执行：

```text
python3 -B verify_web_intent.py candidate.jar --all-entries phase7-all-entry-fixture.zip
```

脚本创建独立 Docker 内部网络、数据库和未发布端口的应用。完整应用接收合成 Webhook。飞书探针从同一候选 JAR 加载生产队列代码，连接这次验收专用的 PostgreSQL 和 Prometheus。它只处理合成群消息并查询待发送记录。没有飞书客户端或真实凭据。

## 核对结果

- 通过普通聊天、SSE、手动 API 和告警调查读取同一个资产部署。Web 普通聊天和 SSE 按部署定位。手动 API 与飞书可用同一个事件 ID 来定位部署。
- 告警调查查询触发前 15 分钟。人工查询使用请求指定的窗口，默认 10 分钟。不同入口应共享部署和环境约束，允许时间窗不同。
- 对照另一个环境里的同名监控序列。记录唯一的请求终态和实际 Prometheus 查询，确认没有查询另一个环境。
- 检查跨环境、缺少调查权限、复本歧义和部署停用等拒绝场景。确认重复飞书消息只对应一条待发送记录，并且重复告警和恢复沿用原事件 ID。
- 检查飞书复盘和证据回执携带原事件，复盘读取不新增现场调用。无审核权限的账号不得确认复盘，也不得修改复盘版本。

## 复验复盘证据和 Web 意图

对修复候选加上 `--review-intents`。脚本启动一个额外的隔离应用实例，打开 `ARGUS_CHAT_MODEL_INTENT=true`，通过环境变量 `DASHSCOPE_API_KEY` 调用百炼。使用合成问题、部署标签和事件 UUID，不把事件复盘正文送到意图模型。验证飞书复盘及证据回执显示保存在工具记录中的抓取成功与样本总数，并验证普通聊天和 SSE 的有权复盘、跨环境拒绝、缺少事件 UUID 和变更拒绝。

```text
python3 -B verify_web_intent.py candidate.jar --all-entries phase7-all-entry-fixture.zip --review-intents
```

Web 复盘需要在当前消息明确提供事件 UUID，并拥有该事件环境的资产读取权限。模型只提供意图和候选 UUID，服务端只读该事件自己的已存证据。聊天不执行变更。模型意图默认保持关闭。

抓取样本摘要来自新候选运行时写入的工具记录。仅有旧版报告正文的历史事件不会自动回填。飞书回执仅验证到队列，正式投递不在本次范围。
