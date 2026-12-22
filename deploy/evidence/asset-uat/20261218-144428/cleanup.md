# 清理与最终状态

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
