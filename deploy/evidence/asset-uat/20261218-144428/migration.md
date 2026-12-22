# 数据迁移、回退与再升级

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
