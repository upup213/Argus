from pathlib import Path
import json,collections
e=Path('deploy/evidence/asset-uat/20261218-144428')
(e/'defects.md').write_text("""# 缺陷与复现记录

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
""",encoding='utf-8')
replay=json.loads((e/'replay-result.json').read_text(encoding='utf-8'))
stages=collections.Counter(x['stage'] for x in replay['steps'])
(e/'trace.md').write_text(f"""# 请求轨迹与现场核验

## 本地资产请求

trace.json 记录请求 ID、入口响应和 mock 调用计数。模型入口、ChatService、AiOpsService 为零。CHAT-05 还执行 verifyNoInteractions。该证据使用真实 HTTP 与 PostgreSQL，模型及调查入口采用 Mockito，不能直接推断远端所有出口均无调用。

CHAT-06 另验证资产回答不进入历史，普通追问读取空历史后才写入普通会话消息。

## 远端资产请求与现场观察分开

verification.json 的 requests 含真实普通聊天、SSE 和 resolve 的独立请求 ID。请求使用 verified-51 的只读账号，返回 deployment-seckill-01 和 HOST_SERVICE。

verified_facts 是验收脚本独立读取 Prometheus targets 与 Loki 精确标签流的结果。Prometheus 的 job 为 seckill、instance 为 seckill-01，目标主机核对 HOST_SERVICE。Loki 以同一 job/instance 加 service_name=seckill-app 核对，时间范围为采样时刻前 72 小时。

这些现场操作由验收脚本发起，没有归入资产查询本身的现场调用计数。

## 隔离模拟告警

事件 ID 为 {replay['event_id']}。入口返回 202，分析结果为 {replay['analysis_status']}，恢复后状态为 {replay['final_status']}，恢复请求仍对应同一事件。

完整脱敏步骤在 replay-result.json。本轮出现的阶段及次数为 {json.dumps(dict(stages),ensure_ascii=False)}。

回放期间资产请求 ID 为 {replay['asset_request_id']}，资产聊天成功。关联日志有 {replay['asset_log_count']} 行，匹配诊断关键字有 {replay['asset_diagnostic_log_count']} 行。这一观察不足以证明全部远端调用入口为零，因此 E2E-05 与 REG-03 保留 BLOCKED。

回放 trace 中 executor 的 EMPTY 表示实际返回空结果，不能据此声称采集到了故障证据。本轮没有注入业务故障，也没有使用模型生成结论替代现场事实。
""",encoding='utf-8')
(e/'migration.md').write_text("""# 数据迁移、回退与再升级

## 升级

部署前保存旧包、app.env、Compose 配置、完整事件数据库 dump 和逐事件内容摘要。正式库有 19 条原事件。新包替换后资产表可用，原事件行数与内容摘要一致。

本地 DB-02 使用旧包事件 schema、单条哨兵事件及隔离 schema 验证迁移，重复初始化后事件内容不变，资产写入及读取可用。证据为 migration.json。

## 隔离库回退验证

先备份回放测试库，再让独立测试容器运行 previous.jar，保留新增资产表。旧包健康 UP，原模拟事件 API 返回 200、ID 不变。资产历史全部行的摘要与回退前一致。

随后让同一测试容器重新运行新包，健康 UP，资产 resolve 返回 200，能解析 replay-deployment，资产历史摘要不变。结果为 DB-06 PASS，详见 rollback-result.json。

正式应用没有回退。旧包仅在隔离容器临时运行，测试完成后该容器已删除。

## 正式数据核对

将升级前完整 dump 恢复至本轮独立基线库。对原有 public 表逐表比较行数及排序后的行 JSON 内容摘要。以下七张表全部一致。

- alert_events
- alert_trace_steps
- feishu_actions
- feishu_channels
- feishu_outbox
- incident_history
- incident_members

结果见 formal-data-comparison.json。对比后基线库已删除。新建 asset_revision 与 verified-51 真实资产属于本轮授权新增内容，不作为原表零变化的比较对象。

数据库备份没有导出到聊天或普通本地证据。受控备份保留在 HOST_AGENT 的 /opt/argus/releases/20261218-144428，目录权限为 0700，敏感配置及数据库 dump 设为 0600。

旧包已退出正式运行，保留 previous.jar 供问题恢复使用。清理旧运行版本没有删除必要回滚备份。
""",encoding='utf-8')
(e/'cleanup.md').write_text("""# 清理与最终状态

## 已完成

- 删除本轮远端隔离容器 argus51-uat-20261218-144428。
- 删除隔离数据库 argus51_uat_20261218144428 和本轮备份比较基线库。
- 清空验收专用 Redis database 1，没有清空正式 database 0。
- 从正式资产配置移除 writer-a、reader-a、reader-ab 测试账号。
- 将 initializer 的环境范围限制为 verified-51。
- 停止本地运行编号对应的 PostgreSQL 实例，保留本地证据数据，没有删除此前已有的 argus51pg 工具目录。
- 远端清理后应用健康 UP，再次真实普通聊天及 SSE 均通过。

## 有意保留

- 正式新版应用及原有依赖服务。
- 新增 argus-session-redis，作为会话 Redis 依赖，仅容器内网可达，没有公开宿主端口。该资源由本轮执行时选择部署。
- verified-51 中现场核实的真实主机、服务与部署资产。
- initializer 写账号和 real-reader 只读账号，均限 verified-51。凭据只保留在远端受控 asset-auth.json 和属性配置中，未贴入报告。
- HOST_AGENT /opt/argus/releases/20261218-144428 下旧包、旧配置、升级前及隔离测试数据库备份，以及受控回放原始事件和轨迹。隔离数据备份含测试数据，未混入正式库。
- 本地临时 PostgreSQL 数据目录及验收日志，用于追溯，服务已停止。

正式通知配置沿用原部署。模拟告警只发给禁用飞书的隔离实例，没有要求改变正式通知策略，也没有主动测试正式通知。

## 部署期间的异常及恢复

启用内存会话配置曾导致 SessionStore 多实现冲突，应用短暂不可用。已撤销该配置并验证恢复，再新增独立内网 Redis，完成业务接口复测。

首次 SSH 指纹未通过独立渠道核实。后续操作校验与 discovery.json 首次记录一致，仍保留此身份核实限制。

最终清理证据见 cleanup-result.json，业务复测见 verification.json。
""",encoding='utf-8')
# Prevent accidentally retrying the configuration known to stop the app.
p=Path('deploy/asset_uat_release.py');s=p.read_text(encoding='utf-8')
start=s.index("    elif mode=='session-config':")
end=s.index("    elif mode=='replay':",start)
s=s[:start]+"    elif mode=='session-config':\n        raise RuntimeError('Disabled after verified SessionStore bean conflict; use the deployed internal Redis configuration')\n"+s[end:]
p.write_text(s,encoding='utf-8')
print('Wrote defects.md, trace.md, migration.md, cleanup.md')
