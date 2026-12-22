# 缺陷与复现记录

均针对本轮新包。未修改业务源码，问题保留供开发修复。

## D-01 资产鉴权拒绝返回 500

优先级建议为 P1，影响 SEC-02、SEC-03、SEC-08、SEC-10、E2E-06。

使用有效 X-API-Key，访问 GET /api/assets 或 resolve。分别缺少资产身份、使用错误 token、账号与 token 不匹配、只读账号写入、访问未授权环境或未配置资产账号。

预期为 403，实际为 500，响应为脱敏 internal error。远端 real-reader 查询 uat-a 同样复现。已执行分支未观察到隐藏资产返回，不能将错误状态码等同于越权成功。

本地失败用例在首个错误状态码停止，其余分支执行情况见 requests.jsonl，未执行分支需修复后补测。

证据包括 http-cases.json、requests.jsonl、verification.json。源码定位为 org.example.common.GlobalExceptionHandler，兜底 Exception 处理器将资产服务抛出的 ResponseStatusException 捕获为 500，未保留其状态。

## D-02 非法资产输入及引用返回 500

优先级建议为 P1，影响 SEC-07、DB-05。

持有写入权限时提交非法资产输入，或创建指向不存在 HOST/SERVICE 的 DEPLOYMENT。预期 400，实际 500。失败后续组合未全部完成，不能据此声明所有非法输入均已覆盖。

证据为 http-cases.json 与 requests.jsonl。源码异常映射问题与 D-01 一致。

## D-03 乐观锁冲突返回 500

优先级建议为 P1，影响 DB-04。

两个客户端使用相同 expected revision 并发更新同一资产。预期恰好一个 200、另一个 409，实际为 [200, 500]。数据库没有重复版本写入，失败在 HTTP 契约。

证据为 http-cases.json 与 requests.jsonl。修复后需重测冲突码及 revision 连续性。

## D-04 内存会话模式无法启动

优先级建议为 P1。

设置 session.store=memory 后重建应用。InMemorySessionStore 按条件注册，RedisSessionStore 无相应互斥条件仍注册，依赖 SessionStore 的组件出现多个候选，应用启动失败。

本轮曾对远端应用启用该配置并造成短暂中断。已撤销并恢复，最终使用内网 Redis，健康 UP。该问题未通过修改业务源码修复。

证据为 release.jsonl 中 session-config、recover、operation 记录，以及两个 SessionStore 源码注解。

## D-05 原远端缺少可用会话 Redis

优先级建议为 P1，属于环境配置问题，本轮已处理。

新包首次启动健康 UP，但真实资产聊天返回 500，选取的错误日志包含 RedisConnectionFailureException。健康 UP 没有覆盖该业务依赖。

本轮新增 argus-session-redis，使用 Redis 7、Docker 内网连接、无宿主端口。通过 spring.data.redis.host/port/password 的直接属性配置连接，真实聊天及 SSE 复测通过。保留该实例作为新版会话依赖。

## 尚缺的证据

E2E-05、REG-03 需要远端完整请求级调用计数。目前只有关联日志和本地 mock 入口计数，不能证明远端资产请求对全部模型、Planner、Executor、Prometheus、Loki 都为零调用。状态保留 BLOCKED。

数据库断连测试中查询可能等待约 30 秒，恢复后的首次请求也可能 500，随后重试约 2647ms 成功。这是本轮可用性观察，TRD 没有规定恢复时限，未擅自新增通过门槛。
