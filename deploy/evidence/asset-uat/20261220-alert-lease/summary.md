# Argus 告警分析租约回归

2026-12-20，本机回环 PostgreSQL，隔离验证通过。正式部署、回滚资源和历史验收记录未修改。未发送飞书消息。

## 行为与结果

修复前，真实 PostgreSQL 测试复现 `firing → running → resolved → 租约过期` 后状态仍为 `running`。过期且用尽尝试次数的 firing 任务虽然进入 `dead`，却残留 `processing_started_at`。

修复后，调度器扫描过期任务时把已恢复的任务归为 `skipped`，记录跳过原因并清空租约与重试时间。仍在告警、已用尽尝试次数的任务归为 `dead`，同样清理时间字段。未到期的租约可以照常提交报告。仍在告警且有剩余次数的过期任务继续按原规则重领。事件 ID、恢复状态及尝试次数保留，无数据库迁移。

| PostgreSQL 回归 | 结果 |
|---|---|
| 恢复先到、租约再过期，首次和最后一次尝试均跳过，旧 Worker 不能写入结果 | 通过 |
| 恢复先到、租约仍有效，活动 Worker 可以完成并保存报告 | 通过 |
| firing 过期后重领并递增尝试次数，旧 Worker 的成功和失败写入都不影响新尝试 | 通过 |
| 重试未到期不领取，达到上限且过期进入 dead，清除租约时间 | 通过 |
| 暂时失败后重试成功，最终尝试失败后进入 dead 且保留原因 | 通过 |
| 十个并发投递只插入一个事件，十个并发领取只产生一次尝试 | 通过 |
| resolved 先到时迟到 firing 不重开，新开始时间可以创建事件 | 通过 |

JDK 17 下执行 `mvn package`，200 项通过、12 项跳过、0 项失败，包含上表 7 项。包来自当前工作区的隔离构建目录，未覆盖上一验收包。`target/argus-alert-lease-local.jar` SHA-256 为 `3ae78b88f38ce1b02e082d3184cfc10bb192fddc212a3997a5aba03b052944e3`。这是本地测试构建，正式候选还需绑定源码提交及部署配置。

单独执行 `mvn verify` 时，覆盖率门禁仍失败。`org.example.service` 指令覆盖率 62%，`org.example.agent.tool` 67%，门槛均为 70%。用修复前的 SQL 和原测试集在独立构建目录复跑，两个包在同一门槛失败。本轮未降低覆盖率要求。

## 复现

在仅监听 `127.0.0.1` 的一次性 PostgreSQL 上创建 `argus_alert_lease_test` 数据库和可建 schema 的 `argus` 测试账号。每条用例使用独立 schema，应用现有建表脚本，结束后删除测试 schema。测试直接更新租约时间戳让任务超过 15 分钟，避免真实等待。并发回归调用仓储层，保留正式部署入口的 HTTP 和 Worker 重启验收。

```powershell
$env:ARGUS_ALERT_LEASE_TEST_JDBC = 'jdbc:postgresql://127.0.0.1:55497/argus_alert_lease_test'
# 如使用密码认证，请在当前终端为 ARGUS_ALERT_LEASE_TEST_PASSWORD 设置测试密码。
mvn '-Dtest=AlertEventLeasePostgresTest' test
```

本机独立 PostgreSQL 的 `server_version` 为 `19.0`。部署 Compose 使用 PostgreSQL 16，仍需随最终候选在该版本上验证。过期状态由启用的调度器在后续轮询时清理。
