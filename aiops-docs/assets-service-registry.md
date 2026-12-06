# 服务清单与版本

> 数据性质：合成（脱敏模拟），非真实生产数据
> 适用范围：评测与演示
> 版本：v1　最后更新：2026-11-30

## 服务总表

| 服务名 | 版本 | 负责人 | 层级 | 技术栈 | 部署实例 |
|---|---|---|---|---|---|
| gateway-service | 2.4.1 | 网关组 | 接入层 | Spring Cloud Gateway 4.1 / Nginx 1.24 | 10.2.1.11, 10.2.1.12 |
| auth-service | 1.9.3 | 平台组 | 接入层 | Spring Boot 3.2.12 / Redis 7.0 | 10.2.2.21 |
| user-service | 3.5.2 | 用户组 | 业务层 | Spring Boot 3.2.12 / MySQL 8.0 | 10.2.2.22 |
| order-service | 3.2.12 | 交易组 | 业务层 | Spring Boot 3.2.12 / MySQL 8.0 | 10.2.3.4, 10.2.3.5 |
| payment-service | 3.1.8 | 交易组 | 业务层 | Spring Boot 3.1.8 / Redis 7.0 | 10.2.4.7, 10.2.4.8 |
| inventory-service | 2.8.4 | 供应链组 | 业务层 | Spring Boot 3.1.8 / MySQL 8.0 | 10.2.5.31 |
| search-service | 4.1.0 | 搜索组 | 业务层 | Spring Boot 3.2.12 / Elasticsearch 8.11 | 10.2.6.41 |
| notification-service | 1.4.7 | 平台组 | 支撑层 | Spring Boot 3.1.8 / RocketMQ | 10.2.7.51 |
| report-service | 2.2.5 | 数据组 | 支撑层 | Spring Boot 3.2.12 / MySQL 8.0 | 10.2.8.61 |
| admin-service | 1.1.2 | 平台组 | 支撑层 | Spring Boot 3.2.12 / MySQL 8.0 | 10.2.9.71 |

## 服务说明

- **gateway-service**：归属于网关组，位于接入层，使用 Spring Cloud Gateway 4.1 / Nginx 1.24，当前版本 2.4.1，部署在 2 台实例上，下游依赖 auth-service、user-service、order-service、search-service。
- **auth-service**：归属于平台组，位于接入层，使用 Spring Boot 3.2.12 / Redis 7.0，当前版本 1.9.3，部署在 1 台实例上，下游依赖 user-service、redis-cluster。
- **user-service**：归属于用户组，位于业务层，使用 Spring Boot 3.2.12 / MySQL 8.0，当前版本 3.5.2，部署在 1 台实例上，下游依赖 mysql-cluster。
- **order-service**：归属于交易组，位于业务层，使用 Spring Boot 3.2.12 / MySQL 8.0，当前版本 3.2.12，部署在 2 台实例上，下游依赖 payment-service、inventory-service、user-service、mysql-cluster。
- **payment-service**：归属于交易组，位于业务层，使用 Spring Boot 3.1.8 / Redis 7.0，当前版本 3.1.8，部署在 2 台实例上，下游依赖 mq-cluster、redis-cluster。
- **inventory-service**：归属于供应链组，位于业务层，使用 Spring Boot 3.1.8 / MySQL 8.0，当前版本 2.8.4，部署在 1 台实例上，下游依赖 mysql-cluster。
- **search-service**：归属于搜索组，位于业务层，使用 Spring Boot 3.2.12 / Elasticsearch 8.11，当前版本 4.1.0，部署在 1 台实例上，下游依赖 es-cluster、inventory-service。
- **notification-service**：归属于平台组，位于支撑层，使用 Spring Boot 3.1.8 / RocketMQ，当前版本 1.4.7，部署在 1 台实例上，下游依赖 mq-cluster。
- **report-service**：归属于数据组，位于支撑层，使用 Spring Boot 3.2.12 / MySQL 8.0，当前版本 2.2.5，部署在 1 台实例上，下游依赖 order-service、mysql-cluster。
- **admin-service**：归属于平台组，位于支撑层，使用 Spring Boot 3.2.12 / MySQL 8.0，当前版本 1.1.2，部署在 1 台实例上，下游依赖 user-service、mysql-cluster。

## 版本管理约定

服务版本采用语义化版本号。发版需走变更流程，预发验证通过后再上生产。同一服务的多个实例在灰度期间允许存在版本差异，全量发布完成后必须对齐。
