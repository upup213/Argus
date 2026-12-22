# 5.1 验收问题修复与本地复测

本记录对应原始验收 deploy/evidence/asset-uat/20261218-144428。原始 48 项验收结论保留，未修改原证据。

## 已修复代码

D-01、D-02、D-03 共用 HTTP 异常映射根因。GlobalExceptionHandler 新增 ResponseStatusException 处理，保留状态且隐藏异常 reason。错误请求体、缺少必需参数和参数转换失败映射为 400。非预期异常仍脱敏返回 500。

D-04 在 RedisSessionStore 增加条件，默认或 session.store=redis 时注册，memory 时只注册 InMemorySessionStore。新增测试验证默认、显式 Redis 以及无需 Redis bean 的内存模式。

D-05 是原测试 Agent 已处理的远端会话 Redis 依赖问题。本次没有变更远端或重新部署。健康 UP 不代表业务依赖完整，仍需真实聊天和 SSE 复验。

## 复测范围

2026-12-18 本地复测 BUILD SUCCESS。57 项 JUnit 测试，0 失败、0 错误、0 跳过。其中 AssetHttpAcceptanceTest 内部 35 项 HTTP 用例全部 PASS。使用 Java 17，无需跳过覆盖率。

Java 17、本机临时 PostgreSQL、独立 argus_uat 和 argus_feishu_test 数据库。执行测试 Agent 交付的 AssetHttpAcceptanceTest，使用真实 Tomcat、鉴权过滤器、全局异常处理器及数据库。模型和调查入口由原验收类模拟隔离。

本轮迁移子用例使用当前事件脚本作为初始化基线，仅证明当前事件表与资产升级兼容。原报告从旧部署包提取脚本的升级证据仍为历史版本升级依据。本轮不宣称重新完成远端回退部署。

## 待远端复验

- 将修复包部署后重跑原失败的 DB-04、DB-05、SEC-02、SEC-03、SEC-07、SEC-08、SEC-10、E2E-06，覆盖各项全部子场景。
- 在独立应用验证 memory 模式启动，正式 Redis 模式仍正常。
- E2E-05、REG-03 保持 BLOCKED，需要覆盖模型、Planner、Executor、Prometheus、Loki 的远端请求级出口计数。本地 mock 计数不能替代。
- 本次未压测、未故障注入、未发外部消息、未写正式记忆或正式资产。
- 原验收首次 SSH 指纹缺少独立核实的限制仍然存在。后续部署前应通过可信渠道完成核实。

本地证据与原始验收分开保存。最终结果见 results.json，HTTP 子用例见 http-cases.json，脱敏请求见 requests.jsonl。
