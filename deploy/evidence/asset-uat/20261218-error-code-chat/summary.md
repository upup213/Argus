# 5.3 查码工具与对话接入

2026-12-18 用 Java 17、本地 Tomcat 和独立回环 PostgreSQL 验证。运行 `AssetHttpAcceptanceTest,AssetsTest`，43 项 HTTP 验收和 2 项资产 JUnit 测试通过。测试禁用了故障注入，模型和调查服务使用测试替身。本轮未执行双机验收或发布。

- CODE-03 通过 Spring AI 工具回调核对服务别名、提交来源和多部署提示，并核对未认证、跨环境、跨服务、词典缺失及无效时间。工具在 HTTP 请求上下文释放后仍按已捕获的授权执行。
- CODE-04 分别验证普通聊天和 SSE 的查码、歧义提示、越权和缺词典。SSE 成功响应顺序为 session、content、done。八个请求 ID 各有一条终态，模型、Planner、Executor、Prometheus、Loki 五项计数均为零。使用 `LOGGING_PATTERN_LEVEL=%5p`。

见 [用例](cases.json)、[请求和响应](requests.json)及[终态日志](request-evidence.log)。本报告只覆盖 5.3 的本地验证。早前正式环境及 5.1、5.2 的验收记录保持不变。
