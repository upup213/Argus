# 压测机部署与 5.1 复验交接

2026-12-18，发布编号 session-20261218-154901。

- 修复包 SHA-256 为 3b93ed195e5a0e4d87479f4dc998f7b289481a6667ef300884f4ff9b1766a6fc。离线构建复用此前本地测试通过的工作区，本次打包未重跑测试。
- HOST_AGENT 原 Compose 项目增加 session-managed.yaml，保留数据库、告警、日志和资产覆盖。Redis 由 Compose 管理，有独立内部网络和数据卷，无宿主端口发布。
- 迁移前保留 Redis RDB 备份。扫描到 4 条会话，使用 Redis 原生 COPY 迁移以保留 TTL。切换和冒烟后，新 Redis 有 5 条带过期时间的键。旧 Redis 仍保留。
- 应用健康 UP，Redis healthy，普通聊天与 SSE 返回真实秒杀实例。不可见环境 HTTP 403，非法时间 HTTP 400，既有告警读取 HTTP 200。
- 上一版 JAR、部署环境配置和会话备份保存在 HOST_AGENT 的 /opt/argus/releases/session-20261218-154901。恢复旧 JAR 和旧 Compose 环境配置后，只重建应用并复验聊天。保留两个 Redis 及其卷至复验结束。回滚到旧 Redis 时，切换后新增的会话不会自动合并。
- SSH 使用既有验收记录的主机密钥指纹，未通过独立渠道补验首次指纹。

请测试 Agent 从 [原始验收](20261218-144428/summary.md) 和 [修复记录](20261218-local-fix/summary.md) 继续。复验全部原失败项，尤其在隔离环境验证写入冲突为 409。E2E-05、REG-03 仍需请求级零现场调用证据。本次只做部署冒烟，未执行压测、故障注入或正式告警回放。
