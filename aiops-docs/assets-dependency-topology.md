# 服务依赖拓扑

> 数据性质：合成（脱敏模拟），非真实生产数据
> 适用范围：评测与演示
> 版本：v1　最后更新：2026-11-30

## 调用关系总表

| 调用方 | 被调方 | 协议 | 超时 | 重试 | 降级策略 |
|---|---|---|---|---|---|
| gateway-service | auth-service | HTTP | 1000ms | 1 次 | 返回 401 并提示重新登录 |
| gateway-service | user-service | HTTP | 1000ms | 1 次 | 返回缓存用户信息 |
| gateway-service | order-service | HTTP | 2000ms | 0 次 | 返回降级提示页，不重试避免放大 |
| gateway-service | search-service | HTTP | 1500ms | 1 次 | 返回空结果并提示稍后重试 |
| auth-service | user-service | HTTP | 800ms | 1 次 | 拒绝登录 |
| auth-service | redis-cluster | RESP | 200ms | 2 次 | 降级为本地会话缓存 |
| order-service | payment-service | HTTP | 3000ms | 0 次 | 写入重试队列，返回处理中 |
| order-service | inventory-service | HTTP | 1500ms | 1 次 | 标记待补库存，不阻断下单 |
| order-service | user-service | HTTP | 800ms | 1 次 | 使用下单时快照 |
| payment-service | redis-cluster | RESP | 200ms | 2 次 | 拒绝支付并提示稍后重试 |
| payment-service | mq-cluster | TCP | 500ms | 3 次 | 本地落盘，稍后补偿 |
| search-service | es-cluster | HTTP | 1500ms | 1 次 | 返回缓存搜索结果 |
| search-service | inventory-service | HTTP | 1000ms | 1 次 | 库存字段显示未知 |
| notification-service | mq-cluster | TCP | 500ms | 3 次 | 告警人工补发 |
| report-service | order-service | HTTP | 5000ms | 0 次 | 使用昨日快照 |
| admin-service | user-service | HTTP | 800ms | 1 次 | 只读模式 |

## 关键链路说明

- 网关层是唯一外部入口，所有请求先经过 **gateway-service** 鉴权后再转发；
- 下单链路为 **gateway → order → payment / inventory**，其中支付超时不重试，直接写入重试队列，避免重复扣款；
- 报表服务对订单服务设置 5 秒超时且不重试，超时后使用昨日快照；
- 中间件（MySQL、Redis、MQ、ES）为共用依赖，任一故障都可能引发跨服务级联问题。
