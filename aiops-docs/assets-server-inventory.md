# 服务器资产清单

> 数据性质：合成（脱敏模拟），非真实生产数据
> 适用范围：评测与演示
> 版本：v1　最后更新：2026-11-30

## 实例总表

| 实例 IP | 主机名 | 环境 | 可用区 | CPU | 内存 | 磁盘 | 操作系统 | 运行服务 |
|---|---|---|---|---|---|---|---|---|
| 10.2.1.11 | gw-prod-01 | prod | az-a | 8C | 16G | 200G | CentOS 7.9 | gateway-service |
| 10.2.1.12 | gw-prod-02 | prod | az-b | 8C | 16G | 200G | CentOS 7.9 | gateway-service |
| 10.2.2.21 | auth-prod-01 | prod | az-a | 4C | 8G | 100G | CentOS 7.9 | auth-service |
| 10.2.2.22 | user-prod-01 | prod | az-a | 8C | 16G | 300G | CentOS 7.9 | user-service |
| 10.2.3.4 | order-prod-01 | prod | az-a | 16C | 32G | 500G | CentOS 7.9 | order-service |
| 10.2.3.5 | order-prod-02 | prod | az-b | 16C | 32G | 500G | CentOS 7.9 | order-service |
| 10.2.4.7 | pay-prod-01 | prod | az-a | 8C | 16G | 300G | CentOS 7.9 | payment-service |
| 10.2.4.8 | pay-prod-02 | prod | az-b | 8C | 16G | 300G | CentOS 7.9 | payment-service |
| 10.2.5.31 | inv-prod-01 | prod | az-a | 8C | 16G | 300G | CentOS 7.9 | inventory-service |
| 10.2.6.41 | search-prod-01 | prod | az-a | 16C | 64G | 1T | CentOS 7.9 | search-service |
| 10.2.7.51 | notify-prod-01 | prod | az-a | 4C | 8G | 100G | CentOS 7.9 | notification-service |
| 10.2.8.61 | report-prod-01 | prod | az-a | 8C | 32G | 500G | CentOS 7.9 | report-service |
| 10.2.9.71 | admin-prod-01 | prod | az-a | 4C | 8G | 100G | CentOS 7.9 | admin-service |
| 10.3.3.4 | order-stg-01 | staging | az-a | 8C | 16G | 300G | CentOS 7.9 | order-service |
| 10.3.4.7 | pay-stg-01 | staging | az-a | 4C | 8G | 200G | CentOS 7.9 | payment-service |
| 10.4.1.11 | gw-test-01 | test | az-a | 2C | 4G | 50G | CentOS 7.9 | gateway-service |
| 10.4.3.4 | order-test-01 | test | az-a | 4C | 8G | 100G | CentOS 7.9 | order-service |
| 10.4.4.7 | pay-test-01 | test | az-a | 4C | 8G | 100G | CentOS 7.9 | payment-service |
| 10.4.9.71 | admin-test-01 | test | az-a | 2C | 4G | 50G | CentOS 7.9 | admin-service |

## 重点实例说明

- **10.2.1.11（gw-prod-01）**：主入口节点，承接全部外部流量。配置 8C / 16G / 磁盘 200G，位于 az-a，运行 gateway-service。
- **10.2.1.12（gw-prod-02）**：备用入口节点，az-b 机房。配置 8C / 16G / 磁盘 200G，位于 az-b，运行 gateway-service。
- **10.2.2.21（auth-prod-01）**：统一鉴权，强依赖 Redis 会话。配置 4C / 8G / 磁盘 100G，位于 az-a，运行 auth-service。
- **10.2.2.22（user-prod-01）**：用户中心单节点，故障影响全部登录。配置 8C / 16G / 磁盘 300G，位于 az-a，运行 user-service。
- **10.2.3.4（order-prod-01）**：订单主节点，2026-10 由 3.1.x 升级到 3.2.12。配置 16C / 32G / 磁盘 500G，位于 az-a，运行 order-service。
- **10.2.3.5（order-prod-02）**：订单从节点，版本与主节点一致。配置 16C / 32G / 磁盘 500G，位于 az-b，运行 order-service。
- **10.2.4.7（pay-prod-01）**：支付主节点，版本落后于订单服务。配置 8C / 16G / 磁盘 300G，位于 az-a，运行 payment-service。
- **10.2.4.8（pay-prod-02）**：支付从节点，灰度期间曾单独升版。配置 8C / 16G / 磁盘 300G，位于 az-b，运行 payment-service。
- **10.2.5.31（inv-prod-01）**：库存中心单节点，扣减走数据库行锁。配置 8C / 16G / 磁盘 300G，位于 az-a，运行 inventory-service。
- **10.2.6.41（search-prod-01）**：搜索节点，磁盘水位长期偏高。配置 16C / 64G / 磁盘 1T，位于 az-a，运行 search-service。
- **10.2.7.51（notify-prod-01）**：消息通知，消费 MQ 后发短信与站内信。配置 4C / 8G / 磁盘 100G，位于 az-a，运行 notification-service。
- **10.2.8.61（report-prod-01）**：报表服务，夜间跑批，inode 曾告警。配置 8C / 32G / 磁盘 500G，位于 az-a，运行 report-service。
- **10.2.9.71（admin-prod-01）**：运营后台，仅内网访问。配置 4C / 8G / 磁盘 100G，位于 az-a，运行 admin-service。

## 环境划分

生产环境使用 10.2.0.0/16 网段，预发使用 10.3.0.0/16，测试使用 10.4.0.0/16。测试环境配置远低于生产，压测结果不能直接用于容量评估。
