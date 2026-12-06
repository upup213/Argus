# 业务错误码手册

> 数据性质：合成（脱敏模拟），非真实生产数据
> 适用范围：评测与演示
> 版本：v1　最后更新：2026-11-30

本手册按服务模块维护，覆盖订单、支付、库存、搜索、网关、用户及跨服务通用错误。
错误码统一采用「模块前缀_动作_原因」命名，HTTP 状态码仅作参考，网关侧会根据业务语义做统一映射。

维护约定：新增错误码需同步更新告警规则与值班手册；已废弃的错误码不删除，标注「已废弃」并保留原义，避免历史日志无法解读。

## 错误码速查总表

### 速查总表（1）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| GW_UPSTREAM_TIMEOUT | 504 | gateway-service | 网关调用上游服务超时 |
| AUTH_TOKEN_EXPIRED | 401 | auth-service | 访问令牌已过期 |
| ORDER_PAYMENT_TIMEOUT | 504 | order-service | 订单服务调用支付服务超时 |
| ORDER_STOCK_INSUFFICIENT | 409 | order-service | 下单时库存不足 |
| PAY_REFUND_DUPLICATE | 409 | payment-service | 重复退款请求被拒绝 |
| INV_SYNC_DELAY | 500 | inventory-service | 库存同步任务延迟 |
| SEARCH_INDEX_STALE | 503 | search-service | 搜索索引滞后，结果可能过期 |
| REPORT_SNAPSHOT_MISSING | 500 | report-service | 报表快照缺失 |
| INVENTORY_INSUFFICIENT_STOCK | 400 | inventory-service | 库存不足，无法完成扣减 |
| INVENTORY_DEDUCT_LOCK_TIMEOUT | 409 | inventory-service | 扣减时分布式锁获取超时 |
| INVENTORY_DEDUCT_IDEMPOTENCY_REJECTED | 409 | inventory-service | 幂等校验拒绝重复扣减请求 |
| INVENTORY_SYNC_FAILED_UPSTREAM_UNAVAILABLE | 503 | inventory-service | 库存同步失败：上游主数据服务不可用 |
| INVENTORY_REPLENISH_CONFIG_INVALID | 400 | inventory-service | 回补操作参数配置非法 |
| INVENTORY_LOCK_CONTENTION_HIGH | 429 | inventory-service | SKU 级别锁竞争过高，触发限流保护 |
| INVENTORY_OVERSELL_DETECTED | 400 | inventory-service | 检测到超卖行为（已售 > 可用 + 预占） |


### 速查总表（续 2）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| INVENTORY_SYNC_RETRY_EXHAUSTED | 500 | inventory-service | 库存同步重试次数耗尽（默认5次）仍失败 |
| INVENTORY_DEDUCT_CONCURRENCY_VIOLATION | 409 | inventory-service | 并发扣减违反最终一致性约束（如跨仓汇总库存） |
| INVENTORY_REDIS_CONNECTION_BROKEN | 503 | inventory-service | Redis 连接池全部异常，无法访问库存缓存 |
| INVENTORY_SKU_NOT_FOUND_IN_CACHE | 404 | inventory-service | SKU 库存缓存缺失且未启用穿透保护 |
| INVENTORY_VERSION_MISMATCH_ON_UPDATE | 409 | inventory-service | 库存更新时乐观锁版本不匹配 |
| INVENTORY_SYNC_TOPIC_NOT_FOUND | 500 | inventory-service | Kafka 同步 Topic 不存在或 ACL 拒绝访问 |
| INVENTORY_PREALLOC_EXPIRED | 400 | inventory-service | 预占库存已过期，无法用于扣减 |
| INVENTORY_DB_TRANSACTION_TIMEOUT | 500 | inventory-service | 库存 DB 事务执行超时（> 3s） |
| INVENTORY_CONFIG_MISSING_WAREHOUSE_MAPPING | 500 | inventory-service | 仓库映射配置缺失，无法路由库存操作 |
| INVENTORY_RATE_LIMIT_EXCEEDED | 429 | inventory-service | 单用户/单 SKU 请求频次超过配额 |
| INVENTORY_SYNC_SCHEMA_MISMATCH | 500 | inventory-service | 库存同步时字段 schema 不兼容（如 WMS 返回 quantity 字段为 string） |
| SEARCH_INDEX_NOT_FOUND | 404 | search-service | 请求的索引不存在于 Elasticsearch 集群中 |
| SEARCH_QUERY_TIMEOUT | 408 | search-service | Elasticsearch 查询执行超时（超过 client 设置的 timeout） |
| SEARCH_NO_RESULTS | 200 | search-service | 查询成功但返回空结果集（非错误，但需业务侧感知） |
| SEARCH_ES_CLUSTER_UNAVAILABLE | 503 | search-service | Elasticsearch 集群整体不可用（主节点失联、全部 data 节点离线或 cluster_health.status=red） |


### 速查总表（续 3）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| SEARCH_ES_SHARD_FAILURE | 500 | search-service | Elasticsearch 查询过程中部分分片返回失败（如 read_only_allow_delete、corrupted shard） |
| SEARCH_CONFIG_INVALID_SYNONYM_RULE | 400 | search-service | 同义词规则配置格式非法或加载失败 |
| SEARCH_DEPENDENCY_KAFKA_TOPIC_MISSING | 503 | search-service | 搜索服务依赖的 Kafka topic（如 search-index-update）不存在或未授权访问 |
| SEARCH_ROUTING_KEY_MISMATCH | 400 | search-service | 请求中指定的 routing key 与索引文档实际 routing 不匹配，导致查询漏数据 |
| SEARCH_CONCURRENT_REQUEST_LIMIT_EXCEEDED | 429 | search-service | 单实例 QPS 超过熔断阈值（基于令牌桶或滑动窗口计数器） |
| SEARCH_IDEMPOTENCY_TOKEN_EXPIRED | 409 | search-service | 幂等操作 token 已过期（如去重缓存 TTL 到期），无法保证结果一致性 |
| SEARCH_IDEMPOTENCY_CACHE_FULL | 503 | search-service | 幂等性缓存（Redis）达到 maxmemory 且 noeviction 策略启用，拒绝新 token 写入 |
| SEARCH_ANALYZER_NOT_FOUND | 400 | search-service | 查询请求中指定的 analyzer 在索引 mapping 中未定义 |
| SEARCH_FIELD_MAPPING_MISMATCH | 400 | search-service | 查询字段类型与索引 mapping 类型不兼容（如对 text 字段执行 range 查询） |
| SEARCH_AGGREGATION_DEPTH_EXCEEDED | 400 | search-service | 聚合嵌套层级超过最大限制（默认 10 层），ES 拒绝执行 |
| SEARCH_SUGGESTION_CONTEXT_MISSING | 400 | search-service | 使用 completion suggester 时未提供必需的 context（如 category、geo_location） |
| SEARCH_REPLICA_UNSYNCED | 500 | search-service | 查询路由到未同步完成的 replica 分片，返回可能陈旧的结果 |
| SEARCH_CONFIG_INVALID_DATE_FORMAT | 400 | search-service | 日期格式配置（如 date_detection、dynamic_date_formats）与实际数据不兼容 |
| SEARCH_DEPENDENCY_OPENSEARCH_MIGRATION_IN_PROGRESS | 503 | search-service | 搜索服务正处于 OpenSearch 迁移灰度阶段，部分流量路由异常 |
| PAYMENT_SERVICE_PAYMENT_FAILED | 400 | payment-service | 支付请求被渠道拒绝或返回失败结果 |


### 速查总表（续 4）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| PAYMENT_SERVICE_REFUND_FAILED | 400 | payment-service | 退款请求未被支付渠道受理或执行失败 |
| PAYMENT_SERVICE_RECONCILIATION_MISMATCH | 500 | payment-service | 对账文件解析或比对后发现资金/订单不平 |
| PAYMENT_SERVICE_CALLBACK_VERIFY_FAILED | 401 | payment-service | 支付渠道回调签名验证失败 |
| PAYMENT_SERVICE_IDEMPOTENCY_KEY_EXPIRED | 409 | payment-service | 幂等键已过期，无法保证重复请求的一致性 |
| PAYMENT_SERVICE_IDEMPOTENCY_CONFLICT | 409 | payment-service | 同一幂等键触发了不可合并的多次请求（如不同金额/渠道） |
| PAYMENT_SERVICE_CHANNEL_TIMEOUT | 504 | payment-service | 调用支付渠道API超时（未收到响应） |
| PAYMENT_SERVICE_CONFIG_CHANNEL_NOT_FOUND | 500 | payment-service | 支付请求指定的渠道代码在配置中心不存在 |
| PAYMENT_SERVICE_CONFIG_CALLBACK_URL_INVALID | 500 | payment-service | 渠道回调地址配置为空、非法URL或HTTPS证书不可信 |
| PAYMENT_SERVICE_DEPENDENCY_RISK_ENGINE_UNAVAILABLE | 503 | payment-service | 风控引擎服务不可用，强制拦截高风险交易 |
| PAYMENT_SERVICE_PAYMENT_AMOUNT_MISMATCH | 400 | payment-service | 支付请求金额与订单系统查询结果不一致 |
| PAYMENT_SERVICE_REFUND_EXCEED_ORIGINAL | 400 | payment-service | 单次退款金额超过原始支付金额剩余可退额度 |
| PAYMENT_SERVICE_CALLBACK_DUPLICATED | 200 | payment-service | 渠道重复推送同一回调，已按幂等逻辑忽略 |
| PAYMENT_SERVICE_PAYMENT_LOCK_TIMEOUT | 423 | payment-service | 支付订单加锁失败（乐观锁/Redis锁超时） |
| PAYMENT_SERVICE_RECONCILIATION_FILE_MISSING | 500 | payment-service | 预期对账文件未在指定路径生成或下载失败 |
| PAYMENT_SERVICE_CHANNEL_CERT_EXPIRED | 500 | payment-service | 调用支付渠道所需的SSL客户端证书已过期 |


### 速查总表（续 5）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| PAYMENT_SERVICE_PAYMENT_RATE_LIMIT_EXCEEDED | 429 | payment-service | 单位时间内支付请求超过租户级/渠道级配额限制 |
| PAYMENT_SERVICE_CALLBACK_PARSE_ERROR | 400 | payment-service | 支付渠道回调报文格式非法，无法反序列化 |
| USER_REGISTRATION_RATE_LIMIT_EXCEEDED | 429 | user-service | 用户注册请求超出限流阈值 |
| USER_LOGIN_INVALID_CREDENTIALS | 401 | user-service | 用户名或密码错误 |
| USER_PROFILE_NOT_FOUND | 404 | user-service | 用户资料不存在 |
| USER_ACCOUNT_DISABLED | 403 | user-service | 账号已被管理员禁用 |
| USER_EMAIL_ALREADY_BOUND | 409 | user-service | 邮箱已被其他账号绑定 |
| USER_REGISTRATION_IDEMPOTENCY_CONFLICT | 409 | user-service | 重复提交注册请求，幂等键已存在 |
| USER_LOGIN_CONCURRENT_SESSION_LIMIT_EXCEEDED | 429 | user-service | 同一用户并发登录会话数超限 |
| USER_PROFILE_UPDATE_CONCURRENCY_CONFLICT | 409 | user-service | 资料更新因乐观锁版本冲突失败 |
| USER_AUTH_JWT_SIGNING_KEY_UNAVAILABLE | 500 | user-service | JWT 签发时无法获取签名密钥 |
| USER_THIRD_PARTY_OAUTH_PROVIDER_UNREACHABLE | 503 | user-service | 第三方 OAuth 提供商（如微信、GitHub）调用超时或拒绝连接 |
| USER_PASSWORD_RESET_TOKEN_EXPIRED | 410 | user-service | 重置密码 Token 已过期 |
| USER_PHONE_NUMBER_INVALID_FORMAT | 400 | user-service | 手机号格式不合法 |
| USER_AVATAR_UPLOAD_SIZE_EXCEEDED | 413 | user-service | 头像文件超过最大允许尺寸 |


### 速查总表（续 6）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| USER_REGISTRATION_SMS_SEND_FAILED | 502 | user-service | 注册短信发送失败 |
| USER_SOCIAL_BIND_ALREADY_EXISTS | 409 | user-service | 第三方社交账号已被绑定到其他用户 |
| USER_MFA_VERIFICATION_REQUIRED | 401 | user-service | 登录需完成 MFA 二次验证 |
| USER_DATA_CONSISTENCY_CHECK_FAILED | 500 | user-service | 用户核心数据跨库校验不一致 |
| USER_PASSWORD_COMPLEXITY_VIOLATED | 400 | user-service | 密码不符合复杂度策略 |
| GATEWAY_ROUTE_NOT_FOUND | 404 | gateway-service | 请求路径未匹配到任何有效路由规则 |
| GATEWAY_ROUTE_AMBIGUOUS | 400 | gateway-service | 请求匹配到多个路由规则，无法唯一确定转发目标 |
| GATEWAY_RATE_LIMIT_EXCEEDED | 429 | gateway-service | 当前请求触发全局或用户级限流策略，被拒绝处理 |
| GATEWAY_AUTH_HEADER_MISSING | 401 | gateway-service | 鉴权中间件检测到必需的认证头（如 X-Auth-Token）缺失 |
| GATEWAY_AUTH_TOKEN_INVALID | 401 | gateway-service | 鉴权头中 token 格式合法但签名失效、过期或非白名单签发方 |
| GATEWAY_UPSTREAM_TIMEOUT | 504 | gateway-service | 网关等待下游服务响应超时（默认 30s），主动断开连接 |
| GATEWAY_DOWNSTREAM_TIMEOUT | 408 | gateway-service | 客户端在网关读取请求体或首行时超时（如大文件上传未及时发送） |
| GATEWAY_UPSTREAM_CONNECT_FAILED | 502 | gateway-service | 网关无法建立到下游服务的 TCP 连接 |
| GATEWAY_MAX_CONNECTIONS_EXCEEDED | 503 | gateway-service | 网关当前活跃连接数达到上限（如 65535），拒绝新连接 |
| GATEWAY_CONFIG_SYNTAX_ERROR | 500 | gateway-service | 动态路由/限流配置 YAML 解析失败，导致部分功能不可用 |


### 速查总表（续 7）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| GATEWAY_DEPENDENCY_UNAVAILABLE | 503 | gateway-service | 网关依赖的核心组件（如 Redis、etcd、Auth Service）健康检查连续失败 |
| GATEWAY_CIRCUIT_BREAKER_OPEN | 503 | gateway-service | 熔断器因下游服务错误率过高（如 50% in 10s）处于 OPEN 状态，直接拒绝请求 |
| GATEWAY_IDEMPOTENCY_KEY_MISSING | 400 | gateway-service | 幂等接口要求必须提供 X-Idempotency-Key 头，但请求中未携带 |
| GATEWAY_IDEMPOTENCY_KEY_CONFLICT | 409 | gateway-service | 相同 X-Idempotency-Key 在有效期内已存在成功执行记录，拒绝重复提交 |
| GATEWAY_CONCURRENT_REQUEST_LIMIT_EXCEEDED | 429 | gateway-service | 单个用户/IP 在指定时间窗口内并发请求数超过阈值（如 10 req/s） |
| GATEWAY_TLS_HANDSHAKE_TIMEOUT | 503 | gateway-service | TLS 握手阶段耗时超时（默认 15s），连接被中断 |
| GATEWAY_UPSTREAM_RESPONSE_CORRUPTED | 502 | gateway-service | 网关接收下游响应时发现协议违规（如 HTTP/1.1 chunked 编码缺失 trailer） |
| GATEWAY_HEADER_SIZE_EXCEEDED | 431 | gateway-service | 请求头总大小超过网关允许上限（默认 8KB） |
| ORDER_CREATE_FAILED | 400 | order-service | 订单创建失败，基础校验或持久化异常 |
| ORDER_CREATE_TIMEOUT | 408 | order-service | 订单创建流程超时（含依赖调用总耗时超阈值） |
| ORDER_DUPLICATE_SUBMIT | 409 | order-service | 检测到重复提交订单（同一用户+同一购物车ID在幂等窗口内） |
| ORDER_STATUS_INVALID_TRANSITION | 400 | order-service | 订单状态非法流转（如已发货订单尝试取消） |
| ORDER_CANCEL_FAILED_LOCK_TIMEOUT | 409 | order-service | 订单取消因分布式锁获取失败而拒绝 |
| ORDER_EXPIRED_BEFORE_PAYMENT | 410 | order-service | 订单已过期（创建后未支付超时），无法再进行支付或取消操作 |
| ORDER_INVENTORY_SHORTAGE | 400 | order-service | 库存不足导致订单创建失败 |


### 速查总表（续 8）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| ORDER_PAYMENT_GATEWAY_UNAVAILABLE | 503 | order-service | 支付网关依赖不可用，无法完成预占或回调注册 |
| ORDER_COUPON_INVALID | 400 | order-service | 优惠券校验失败（失效、已使用、不匹配订单） |
| ORDER_CONCURRENT_UPDATE_CONFLICT | 409 | order-service | 同一订单被多个请求并发修改，DB 乐观锁校验失败 |
| ORDER_ADDRESS_NOT_FOUND | 404 | order-service | 订单创建时收货地址不存在或已被删除 |
| ORDER_RISK_REJECTED | 403 | order-service | 风控系统拦截订单（疑似黑产、刷单等） |
| ORDER_DELIVERY_CONFIG_MISSING | 500 | order-service | 配送配置缺失导致无法生成运单 |
| ORDER_IDEMPOTENT_KEY_EXPIRED | 410 | order-service | 幂等 key 已过期（超过最大保留窗口），拒绝重复处理 |
| ORDER_NOTIFY_CALLBACK_FAILED | 502 | order-service | 订单状态变更后，向下游服务（如积分、消息中心）发送回调失败且重试耗尽 |
| GEN_INVALID_PARAM | 400 | 通用 | 请求参数格式或语义校验失败 |
| GEN_RATE_LIMIT_EXCEEDED | 429 | 通用 | 当前请求被限流策略拒绝 |
| GEN_CIRCUIT_BREAKER_OPEN | 503 | 通用 | 下游服务熔断器处于开启状态，拒绝转发请求 |
| GEN_TIMEOUT_EXCEEDED | 504 | 通用 | 请求在链路中某环节超时（含网关、RPC、DB 等） |
| GEN_SERIALIZATION_FAILED | 500 | 通用 | 序列化/反序列化过程异常（JSON/Protobuf/Kryo） |
| GEN_DB_CONNECTION_UNAVAILABLE | 503 | 通用 | 无法从连接池获取可用数据库连接 |
| GEN_CONFIG_MISMATCH | 500 | 通用 | 运行时配置与预期不一致，触发安全降级或拒绝服务 |


### 速查总表（续 9）

| 错误码 | HTTP | 所属服务 | 含义 |
|---|---|---|---|
| GEN_DEPENDENCY_UNREACHABLE | 503 | 通用 | 关键依赖服务不可达（HTTP 5xx、TCP 连接拒绝、gRPC UNAVAILABLE） |
| GEN_SECRET_LOADING_FAILED | 500 | 通用 | 密钥/证书加载失败（Vault、KMS、本地文件） |
| GEN_CONCURRENT_MODIFICATION | 409 | 通用 | 并发更新冲突（乐观锁校验失败） |
| GEN_IDEMPOTENCY_KEY_EXPIRED | 400 | 通用 | 幂等 Key 已过期，无法校验重复请求 |
| GEN_IDEMPOTENCY_KEY_CONFLICT | 409 | 通用 | 同一幂等 Key 对应多个不兼容的操作（如创建 vs 删除） |
| GEN_CACHE_STALE_READ | 200 | 通用 | 读取到已失效的缓存数据（非错误响应，但业务逻辑异常） |
| GEN_MESSAGE_REDELIVERY_LOST | 500 | 通用 | 消息中间件重投递后丢失原始上下文（traceID、tenantID） |
| GEN_SCHEMA_VALIDATION_FAILED | 400 | 通用 | 请求体 JSON Schema 校验失败 |
| GEN_FILE_UPLOAD_CORRUPTED | 400 | 通用 | 上传文件内容损坏（MD5/SHA256 校验失败） |
| GEN_TENANT_CONTEXT_MISSING | 400 | 通用 | 多租户场景下必需的租户标识未提供或无效 |
| GEN_SYSTEM_CLOCK_SKEW | 401 | 通用 | 系统时钟偏移过大，影响 JWT 签名时效、分布式锁等 |


## gateway-service 错误码明细

### gateway-service 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GW_UPSTREAM_TIMEOUT | 504 | 网关调用上游服务超时 |
| GATEWAY_ROUTE_NOT_FOUND | 404 | 请求路径未匹配到任何有效路由规则 |
| GATEWAY_ROUTE_AMBIGUOUS | 400 | 请求匹配到多个路由规则，无法唯一确定转发目标 |
| GATEWAY_RATE_LIMIT_EXCEEDED | 429 | 当前请求触发全局或用户级限流策略，被拒绝处理 |

- **GW_UPSTREAM_TIMEOUT**（HTTP 504）：网关调用上游服务超时。常见原因：order 或 payment 响应变慢、线程池排队。处理动作：先看上游实例延迟与线程池，再看网关自身连接数。

- **GATEWAY_ROUTE_NOT_FOUND**（HTTP 404）：请求路径未匹配到任何有效路由规则。常见原因：网关路由配置缺失、path pattern 书写错误（如正则未转义）、动态路由未热加载成功。处理动作：检查 etcd/Consul 中 /routes/ 下对应 path 的 JSON 配置；grep 'route_not_found' 日志；观测 metrics: gateway_route_match_total{result='miss'}。

- **GATEWAY_ROUTE_AMBIGUOUS**（HTTP 400）：请求匹配到多个路由规则，无法唯一确定转发目标。常见原因：多条路由 path 重叠（如 '/api/v1/.*' 和 '/api/.*' 同时存在）、Host 和 Path 组合条件冲突。处理动作：执行 curl -X POST http://gw-admin:8080/debug/routes/match?path=/xxx&host=xxx 查看匹配详情；检查 prometheus 指标 gateway_route_ambiguous_count。

- **GATEWAY_RATE_LIMIT_EXCEEDED**（HTTP 429）：当前请求触发全局或用户级限流策略，被拒绝处理。常见原因：Redis 限流计数器服务不可用导致降级为本地内存限流且未同步；配额 YAML 中 burst 值设为 0。处理动作：检查 redis_exporter 指标 redis_up{job='gateway-redis'}；查看日志关键字 'rate_limit_fallback_to_local'；调用 /actuator/metrics/gateway.rate-limit.remaining。


### gateway-service 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GATEWAY_AUTH_HEADER_MISSING | 401 | 鉴权中间件检测到必需的认证头（如 X-Auth-Token）缺失 |
| GATEWAY_AUTH_TOKEN_INVALID | 401 | 鉴权头中 token 格式合法但签名失效、过期或非白名单签发方 |
| GATEWAY_UPSTREAM_TIMEOUT | 504 | 网关等待下游服务响应超时（默认 30s），主动断开连接 |
| GATEWAY_DOWNSTREAM_TIMEOUT | 408 | 客户端在网关读取请求体或首行时超时（如大文件上传未及时发送） |

- **GATEWAY_AUTH_HEADER_MISSING**（HTTP 401）：鉴权中间件检测到必需的认证头（如 X-Auth-Token）缺失。常见原因：上游客户端未透传 header；K8s Ingress annotation 配置 strip_headers=true 错误启用了 header 清洗。处理动作：抓包确认 client→ingress→gateway 链路中 X-Auth-Token 是否全程存在；检查 ingress nginx 日志含 'strip_header' 关键字；查 metrics: gateway_auth_header_missing_total。

- **GATEWAY_AUTH_TOKEN_INVALID**（HTTP 401）：鉴权头中 token 格式合法但签名失效、过期或非白名单签发方。常见原因：JWT 签名密钥在网关与 Auth Service 间不一致；时间戳校验因 NTP 偏移 >5s 失败。处理动作：比对 gateway configmap 中 JWT_PUBLIC_KEY_HASH 与 auth-service secrets 中值；检查节点 chrony offset >5s（chronyc tracking）；查日志 'token_expired_by_x_seconds'。

- **GATEWAY_UPSTREAM_TIMEOUT**（HTTP 504）：网关等待下游服务响应超时（默认 30s），主动断开连接。常见原因：下游服务 FullGC 导致 STW 超 30s；Istio Sidecar proxy 设置的 timeout 低于网关 timeout。处理动作：检查下游服务 JVM GC 日志含 'Total time for which application threads were stopped'；比对 gateway route timeout 与 istioctl proxy-config cluster -n ns svc --port 8080 输出中的 connect_timeout。

- **GATEWAY_DOWNSTREAM_TIMEOUT**（HTTP 408）：客户端在网关读取请求体或首行时超时（如大文件上传未及时发送）。常见原因：Nginx Ingress 配置 client_header_timeout=10s 但网关 read_timeout=60s 不匹配；移动端弱网下分片上传首片延迟。处理动作：检查 ingress controller configmap 中 client_header_timeout；查网关 access log 字段 upstream_response_time=-；观测 metric gateway_downstream_read_timeout_total。


### gateway-service 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GATEWAY_UPSTREAM_CONNECT_FAILED | 502 | 网关无法建立到下游服务的 TCP 连接 |
| GATEWAY_MAX_CONNECTIONS_EXCEEDED | 503 | 网关当前活跃连接数达到上限（如 65535），拒绝新连接 |
| GATEWAY_CONFIG_SYNTAX_ERROR | 500 | 动态路由/限流配置 YAML 解析失败，导致部分功能不可用 |
| GATEWAY_DEPENDENCY_UNAVAILABLE | 503 | 网关依赖的核心组件（如 Redis、etcd、Auth Service）健康检查连续失败 |

- **GATEWAY_UPSTREAM_CONNECT_FAILED**（HTTP 502）：网关无法建立到下游服务的 TCP 连接。常见原因：下游服务 Pod 全部 NotReady（readiness probe 失败）；Service Endpoints 为空；iptables 规则误删导致 DNAT 失效。处理动作：kubectl get endpoints <svc> -n <ns>；检查 kube-proxy logs 含 'endpoints not found'；查 conntrack -L | grep :<port> 连接跟踪条目数是否突增。

- **GATEWAY_MAX_CONNECTIONS_EXCEEDED**（HTTP 503）：网关当前活跃连接数达到上限（如 65535），拒绝新连接。常见原因：C10K 场景下 ulimit -n 未调高；epoll_wait 返回大量 FIN_WAIT2 连接未及时回收（TIME_WAIT 占满端口）。处理动作：执行 ss -s | grep 'TCP:'；检查 sysctl net.ipv4.tcp_tw_reuse=1；观测指标 gateway_connections_active{state='established'} > 0.9 * gateway_max_connections。

- **GATEWAY_CONFIG_SYNTAX_ERROR**（HTTP 500）：动态路由/限流配置 YAML 解析失败，导致部分功能不可用。常见原因：YAML 缩进错误导致 list 解析为空；JSONPath 表达式语法错误（如 $.data[0].id 写成 $.data.0.id）。处理动作：curl http://gw-admin:8080/actuator/gateway/config-errors 获取最近解析异常堆栈；检查 config-reloader 容器日志含 'YAML parse error'。

- **GATEWAY_DEPENDENCY_UNAVAILABLE**（HTTP 503）：网关依赖的核心组件（如 Redis、etcd、Auth Service）健康检查连续失败。常见原因：etcd 集群网络分区导致 gateway 无法 watch 路由变更；Redis 密码变更后 gateway 未滚动更新 secret。处理动作：检查 /actuator/health 响应中 'redis'/'etcd' 子项 status；查日志 'dependency_health_check_failed'；观测指标 gateway_dependency_health_status{component='redis'} == 0。


### gateway-service 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GATEWAY_CIRCUIT_BREAKER_OPEN | 503 | 熔断器因下游服务错误率过高（如 50% in 10s）处于 OPEN 状态，直接拒绝请求 |
| GATEWAY_IDEMPOTENCY_KEY_MISSING | 400 | 幂等接口要求必须提供 X-Idempotency-Key 头，但请求中未携带 |
| GATEWAY_IDEMPOTENCY_KEY_CONFLICT | 409 | 相同 X-Idempotency-Key 在有效期内已存在成功执行记录，拒绝重复提交 |
| GATEWAY_CONCURRENT_REQUEST_LIMIT_EXCEEDED | 429 | 单个用户/IP 在指定时间窗口内并发请求数超过阈值（如 10 req/s） |

- **GATEWAY_CIRCUIT_BREAKER_OPEN**（HTTP 503）：熔断器因下游服务错误率过高（如 50% in 10s）处于 OPEN 状态，直接拒绝请求。常见原因：下游服务返回 5xx 比例突增但未配置 fallback；熔断窗口期设置过短（10s）导致频繁震荡。处理动作：调用 /actuator/gateway/circuitbreakers 查看各服务状态；检查 gateway-metrics 中 gateway_circuit_breaker_open_total；查日志 'circuit breaker opened for service'。

- **GATEWAY_IDEMPOTENCY_KEY_MISSING**（HTTP 400）：幂等接口要求必须提供 X-Idempotency-Key 头，但请求中未携带。常见原因：前端 SDK 版本过低未自动注入 key；OpenAPI spec 中 x-idempotency-required: true 但文档未同步更新。处理动作：检查 OpenAPI spec 中 paths./order POST x-idempotency-required；查网关 access log 是否缺失 X-Idempotency-Key 字段；观测指标 gateway_idempotency_key_missing_total。

- **GATEWAY_IDEMPOTENCY_KEY_CONFLICT**（HTTP 409）：相同 X-Idempotency-Key 在有效期内已存在成功执行记录，拒绝重复提交。常见原因：客户端重试逻辑缺陷（如 500 后无判断直接重发）；Redis idempotency store TTL 设置过长（7d）导致 key 滞留。处理动作：检查 Redis key 'idempotent:<key>' 的 TTL（redis-cli ttl 'idempotent:abc'）；查日志 'idempotency_conflict_for_key'；观测指标 gateway_idempotency_conflict_total。

- **GATEWAY_CONCURRENT_REQUEST_LIMIT_EXCEEDED**（HTTP 429）：单个用户/IP 在指定时间窗口内并发请求数超过阈值（如 10 req/s）。常见原因：爬虫伪造 User-Agent 绕过基础限流；WebSocket 长连接未被限流模块识别，持续发送 ping/pong 计入并发数。处理动作：检查限流规则中是否启用 'per_ip_concurrent' 策略；抓包分析 WebSocket frame 类型；查 metrics: gateway_concurrent_requests{client_ip='x.x.x.x'} > 10。


### gateway-service 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GATEWAY_TLS_HANDSHAKE_TIMEOUT | 503 | TLS 握手阶段耗时超时（默认 15s），连接被中断 |
| GATEWAY_UPSTREAM_RESPONSE_CORRUPTED | 502 | 网关接收下游响应时发现协议违规（如 HTTP/1.1 chunked 编码缺失 trailer） |
| GATEWAY_HEADER_SIZE_EXCEEDED | 431 | 请求头总大小超过网关允许上限（默认 8KB） |

- **GATEWAY_TLS_HANDSHAKE_TIMEOUT**（HTTP 503）：TLS 握手阶段耗时超时（默认 15s），连接被中断。常见原因：客户端使用老旧 TLS 1.0 协议被网关 cipher suite 排除；证书链中 intermediate CA 未正确配置导致 OCSP stapling 超时。处理动作：用 openssl s_client -connect gw.example.com:443 -tls1_2 测试握手；查网关日志 'ssl_handshake_timeout'；观测 metric gateway_ssl_handshake_duration_seconds_bucket。

- **GATEWAY_UPSTREAM_RESPONSE_CORRUPTED**（HTTP 502）：网关接收下游响应时发现协议违规（如 HTTP/1.1 chunked 编码缺失 trailer）。常见原因：下游服务使用 Netty 4.1.80+ 的 bug 版本，chunked 编码写入不完整；Envoy sidecar 配置了 response_buffer_limit 导致截断。处理动作：tcpdump -i any port 8080 -w corrupt.pcap；用 wireshark 分析 HTTP chunked 结构；检查 envoy config 中 http_filters[0].typed_config.envoy.extensions.filters.http.buffer.v3.Buffer。

- **GATEWAY_HEADER_SIZE_EXCEEDED**（HTTP 431）：请求头总大小超过网关允许上限（默认 8KB）。常见原因：客户端错误地将大 base64 图片塞入 Cookie 或自定义 header；OAuth2 introspect 响应中 claims 过多导致 JWT header 膨胀。处理动作：检查 access log 中 request_length 字段；用 curl -v 捕获原始 header 大小；查日志 'header_size_exceeded'；调整 gateway configmap 中 server.max-http-header-size。



## auth-service 错误码明细

### auth-service 明细（1/1）

| 错误码 | HTTP | 含义 |
|---|---|---|
| AUTH_TOKEN_EXPIRED | 401 | 访问令牌已过期 |

- **AUTH_TOKEN_EXPIRED**（HTTP 401）：访问令牌已过期。常见原因：客户端未按约定刷新 token。处理动作：检查刷新逻辑，确认 Redis 会话是否被提前淘汰。



## order-service 错误码明细

### order-service 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| ORDER_PAYMENT_TIMEOUT | 504 | 订单服务调用支付服务超时 |
| ORDER_STOCK_INSUFFICIENT | 409 | 下单时库存不足 |
| ORDER_CREATE_FAILED | 400 | 订单创建失败，基础校验或持久化异常 |
| ORDER_CREATE_TIMEOUT | 408 | 订单创建流程超时（含依赖调用总耗时超阈值） |

- **ORDER_PAYMENT_TIMEOUT**（HTTP 504）：订单服务调用支付服务超时。常见原因：payment 实例 GC 停顿或连接池耗尽。处理动作：先查 payment 的 GC 与连接池，再看 order 线程池排队。

- **ORDER_STOCK_INSUFFICIENT**（HTTP 409）：下单时库存不足。常见原因：热点商品并发扣减，行锁竞争。处理动作：查 inventory 扣减日志与数据库锁等待。

- **ORDER_CREATE_FAILED**（HTTP 400）：订单创建失败，基础校验或持久化异常。常见原因：用户地址ID不存在、库存服务返回空响应、数据库主键冲突或连接超时。处理动作：检查 order_create_fail_total 指标；grep 'OrderCreateException' 和 'SQLIntegrityConstraintViolationException' 在 order-service 日志。

- **ORDER_CREATE_TIMEOUT**（HTTP 408）：订单创建流程超时（含依赖调用总耗时超阈值）。常见原因：库存扣减（inventory-service）RT > 3s 或支付渠道预占（payment-gateway）响应延迟，触发全局 timeout=5s。处理动作：查看 order_create_duration_seconds_p95 指标；检查 trace 中 inventory-service 和 payment-gateway 的 span duration；搜索日志关键字 'timeout after 5000ms'。


### order-service 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| ORDER_DUPLICATE_SUBMIT | 409 | 检测到重复提交订单（同一用户+同一购物车ID在幂等窗口内） |
| ORDER_STATUS_INVALID_TRANSITION | 400 | 订单状态非法流转（如已发货订单尝试取消） |
| ORDER_CANCEL_FAILED_LOCK_TIMEOUT | 409 | 订单取消因分布式锁获取失败而拒绝 |
| ORDER_EXPIRED_BEFORE_PAYMENT | 410 | 订单已过期（创建后未支付超时），无法再进行支付或取消操作 |

- **ORDER_DUPLICATE_SUBMIT**（HTTP 409）：检测到重复提交订单（同一用户+同一购物车ID在幂等窗口内）。常见原因：前端未禁用提交按钮，或客户端重试逻辑未携带唯一 request_id，导致相同 business_key 被多次写入幂等表。处理动作：查询 idempotent_record 表中 business_key 和 status='PROCESSED' 记录；检查 access-log 中重复 X-Request-ID；监控 idempotent_duplicate_reject_total。

- **ORDER_STATUS_INVALID_TRANSITION**（HTTP 400）：订单状态非法流转（如已发货订单尝试取消）。常见原因：状态机配置缺失 TRANSITION_RULES[SHIPPED→CANCELED]，或 DB 中 order.status 被人工误更新为不一致值。处理动作：检查 config-center 中 order.state_machine.rules 配置项；执行 SELECT id,status,updated_at FROM `order` WHERE id='xxx'；搜索日志 'Invalid status transition from SHIPPED to CANCELED'。

- **ORDER_CANCEL_FAILED_LOCK_TIMEOUT**（HTTP 409）：订单取消因分布式锁获取失败而拒绝。常见原因：Redis 分布式锁过期时间（30s）小于业务处理耗时，导致锁提前释放并引发多节点并发 cancel 冲突。处理动作：检查 redis_lock_acquire_fail_total 指标；监控 order_cancel_lock_wait_seconds；搜索日志 'Failed to acquire lock for order' 和 'Lock expired before release'。

- **ORDER_EXPIRED_BEFORE_PAYMENT**（HTTP 410）：订单已过期（创建后未支付超时），无法再进行支付或取消操作。常见原因：定时任务 cleanup-expired-orders 未启用，或订单 TTL 配置错误（如 misconfigured order.ttl.seconds=600 实际应为 1800）。处理动作：确认 config-center 中 order.expiry.ttl.seconds 值；检查 job_scheduler_log 表中 last_run_time；查询 order WHERE status='UNPAID' AND created_at < NOW() - INTERVAL 30 MINUTE。


### order-service 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| ORDER_INVENTORY_SHORTAGE | 400 | 库存不足导致订单创建失败 |
| ORDER_PAYMENT_GATEWAY_UNAVAILABLE | 503 | 支付网关依赖不可用，无法完成预占或回调注册 |
| ORDER_COUPON_INVALID | 400 | 优惠券校验失败（失效、已使用、不匹配订单） |
| ORDER_CONCURRENT_UPDATE_CONFLICT | 409 | 同一订单被多个请求并发修改，DB 乐观锁校验失败 |

- **ORDER_INVENTORY_SHORTAGE**（HTTP 400）：库存不足导致订单创建失败。常见原因：库存服务（inventory-service）返回 STOCK_NOT_ENOUGH，但实际是其缓存与 DB 不一致，或商品维度配置了错误的 stock_threshold。处理动作：调用 inventory-service /v1/stock/{skuId} 接口验证实时库存；检查 inventory_cache_hit_ratio 指标；搜索 inventory-service 日志 'cache-miss-after-write'。

- **ORDER_PAYMENT_GATEWAY_UNAVAILABLE**（HTTP 503）：支付网关依赖不可用，无法完成预占或回调注册。常见原因：payment-gateway 服务实例全部下线，或其 DNS 解析失败（coredns 返回 NXDOMAIN），或 TLS 证书过期导致 HTTP client 连接被拒绝。处理动作：检查 k8s pod 状态及 endpoints；运行 nslookup payment-gateway.default.svc.cluster.local；查看 order-service 日志中 'SSLHandshakeException' 或 'UnknownHostException'。

- **ORDER_COUPON_INVALID**（HTTP 400）：优惠券校验失败（失效、已使用、不匹配订单）。常见原因：coupon-service 返回 INVALID_STATUS，原因为 coupon_config.yaml 中 discount_rules 配置了错误的 min_order_amount=1000，但当前订单金额仅 200。处理动作：检查 config-center 中 coupon.rule.* 配置；调用 coupon-service /v1/coupons/{id}/validate 接口；搜索日志 'CouponValidationFailed: rule.min_order_amount mismatch'。

- **ORDER_CONCURRENT_UPDATE_CONFLICT**（HTTP 409）：同一订单被多个请求并发修改，DB 乐观锁校验失败。常见原因：高并发场景下两个 cancel 请求同时读取 version=5，均以 version=5 提交 update，第二个因 WHERE version=5 不匹配而影响行为为 0。处理动作：监控 order_update_conflict_total；检查 SQL UPDATE ... WHERE version=? 影响行数为 0 的日志；分析 trace 中同 order_id 的并发 cancel 调用时间差。


### order-service 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| ORDER_ADDRESS_NOT_FOUND | 404 | 订单创建时收货地址不存在或已被删除 |
| ORDER_RISK_REJECTED | 403 | 风控系统拦截订单（疑似黑产、刷单等） |
| ORDER_DELIVERY_CONFIG_MISSING | 500 | 配送配置缺失导致无法生成运单 |
| ORDER_IDEMPOTENT_KEY_EXPIRED | 410 | 幂等 key 已过期（超过最大保留窗口），拒绝重复处理 |

- **ORDER_ADDRESS_NOT_FOUND**（HTTP 404）：订单创建时收货地址不存在或已被删除。常见原因：user-service 地址接口返回 404，因 user_address 表中 record_status='DELETED' 但缓存未及时失效，或 address_id 被前端硬编码为测试值。处理动作：调用 user-service /v1/users/{uid}/addresses/{aid}；检查 user_address_cache_evict_fail_total；搜索日志 'Address not found for aid=' and 'record_status=DELETED'。

- **ORDER_RISK_REJECTED**（HTTP 403）：风控系统拦截订单（疑似黑产、刷单等）。常见原因：risk-engine 服务返回 REJECT，因规则引擎加载了错误的 production-risk-rules-v2.yaml，其中 ip_frequency_limit 设置为 1/min（应为 5/min）。处理动作：检查 risk-engine configmap 版本和 checksum；查看 risk-engine audit_log 表中 decision_reason；搜索 'REJECT by rule: ip_frequency_limit_v2'。

- **ORDER_DELIVERY_CONFIG_MISSING**（HTTP 500）：配送配置缺失导致无法生成运单。常见原因：delivery-config service 返回 404，因 region_code='CN_SH' 对应的 delivery_method 配置未在 config-center 中录入，或 default_delivery_zone 缺失。处理动作：查询 config-center 中 delivery.region.CN_SH.*；检查 delivery_config_load_fail_total；搜索日志 'No delivery config found for region CN_SH'。

- **ORDER_IDEMPOTENT_KEY_EXPIRED**（HTTP 410）：幂等 key 已过期（超过最大保留窗口），拒绝重复处理。常见原因：幂等记录 TTL 配置为 24h，但客户端重试周期长达 48h，导致第二次请求时 Redis 中 key 已被自动清理。处理动作：检查 idempotent_ttl_seconds 配置值；监控 idempotent_key_not_found_total；搜索日志 'Idempotent key expired' 和 'key not found in redis'。


### order-service 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| ORDER_NOTIFY_CALLBACK_FAILED | 502 | 订单状态变更后，向下游服务（如积分、消息中心）发送回调失败且重试耗尽 |

- **ORDER_NOTIFY_CALLBACK_FAILED**（HTTP 502）：订单状态变更后，向下游服务（如积分、消息中心）发送回调失败且重试耗尽。常见原因：message-center 服务健康检查失败（/actuator/health 返回 DOWN），或其 Kafka topic partition 不可用导致 producer.send() 抛出 TimeoutException。处理动作：检查 message-center /actuator/health；查看 kafka_topic_partition_unavailable_total；搜索 order-service 日志 'Callback to message-center failed after 3 retries'。



## payment-service 错误码明细

### payment-service 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| PAY_REFUND_DUPLICATE | 409 | 重复退款请求被拒绝 |
| PAYMENT_SERVICE_PAYMENT_FAILED | 400 | 支付请求被渠道拒绝或返回失败结果 |
| PAYMENT_SERVICE_REFUND_FAILED | 400 | 退款请求未被支付渠道受理或执行失败 |
| PAYMENT_SERVICE_RECONCILIATION_MISMATCH | 500 | 对账文件解析或比对后发现资金/订单不平 |

- **PAY_REFUND_DUPLICATE**（HTTP 409）：重复退款请求被拒绝。常见原因：上游重试未带幂等键。处理动作：核对退款单号与幂等键，确认 MQ 是否重复投递。

- **PAYMENT_SERVICE_PAYMENT_FAILED**（HTTP 400）：支付请求被渠道拒绝或返回失败结果。常见原因：第三方支付渠道返回FAILURE/INVALID_SIGNATURE/INSUFFICIENT_BALANCE等明确失败码；商户密钥配置错误导致验签失败。处理动作：检查payment_channel_response_code指标；检索日志中'channel_resp_code='和'ERR_SIG_VERIFY'关键字；核对商户号、API密钥、证书在config-center中的版本一致性。

- **PAYMENT_SERVICE_REFUND_FAILED**（HTTP 400）：退款请求未被支付渠道受理或执行失败。常见原因：原支付订单已超渠道退款时限（如微信7天、支付宝90天）；渠道侧配置了禁止退款开关；退款金额大于原始支付金额。处理动作：查询refund_order表的original_payment_id与payment_order表的expire_time；检查metric refund_channel_reject_rate；搜索日志'channel_refund_limit_exceeded'和'AMOUNT_MISMATCH'。

- **PAYMENT_SERVICE_RECONCILIATION_MISMATCH**（HTTP 500）：对账文件解析或比对后发现资金/订单不平。常见原因：对账文件格式配置错误（如字段分隔符、编码、时间戳时区）；下游财务系统返回的应付数据延迟或缺失；对账引擎内存溢出导致部分记录丢失。处理动作：检查recon_config表中file_encoding、date_format字段；监控recon_job_record_count指标是否骤降；grep日志'Failed to parse line'和'NULL financial_record'。


### payment-service 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| PAYMENT_SERVICE_CALLBACK_VERIFY_FAILED | 401 | 支付渠道回调签名验证失败 |
| PAYMENT_SERVICE_IDEMPOTENCY_KEY_EXPIRED | 409 | 幂等键已过期，无法保证重复请求的一致性 |
| PAYMENT_SERVICE_IDEMPOTENCY_CONFLICT | 409 | 同一幂等键触发了不可合并的多次请求（如不同金额/渠道） |
| PAYMENT_SERVICE_CHANNEL_TIMEOUT | 504 | 调用支付渠道API超时（未收到响应） |

- **PAYMENT_SERVICE_CALLBACK_VERIFY_FAILED**（HTTP 401）：支付渠道回调签名验证失败。常见原因：生产环境误用测试环境的公钥；回调报文被Nginx截断导致body不完整；渠道升级了签名算法但本地未同步更新。处理动作：比对callback_public_key_hash指标与密钥管理中心当前SHA256；检查access_log中request_length与body_bytes_sent差值；搜索日志'Invalid signature algorithm'和'body_truncated'。

- **PAYMENT_SERVICE_IDEMPOTENCY_KEY_EXPIRED**（HTTP 409）：幂等键已过期，无法保证重复请求的一致性。常见原因：Redis中幂等键TTL配置为30分钟，但业务重试周期超过45分钟；集群时钟漂移导致key提前失效。处理动作：检查redis_key_ttl_seconds指标分布；对比应用服务器与Redis节点的ntpq -p输出；检索日志'idempotent_key_expired'及对应idempotency_key。

- **PAYMENT_SERVICE_IDEMPOTENCY_CONFLICT**（HTTP 409）：同一幂等键触发了不可合并的多次请求（如不同金额/渠道）。常见原因：前端重复提交且修改了支付金额后再次发起；灰度发布期间新旧版本对amount字段校验逻辑不一致。处理动作：查询idempotent_record表中相同idempotency_key的多条记录；监控idempotency_conflict_rate指标；搜索日志'conflicting amount'和'version_mismatch'。

- **PAYMENT_SERVICE_CHANNEL_TIMEOUT**（HTTP 504）：调用支付渠道API超时（未收到响应）。常见原因：渠道DNS解析失败；渠道服务端TCP连接池耗尽；K8s Service Endpoint异常导致流量转发到不健康实例。处理动作：检查dns_resolution_duration_seconds_p99；查看k8s endpoints状态；抓包分析tcp_retransmit和'Connection refused'；搜索日志'channel_http_timeout'和'no healthy endpoint'。


### payment-service 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| PAYMENT_SERVICE_CONFIG_CHANNEL_NOT_FOUND | 500 | 支付请求指定的渠道代码在配置中心不存在 |
| PAYMENT_SERVICE_CONFIG_CALLBACK_URL_INVALID | 500 | 渠道回调地址配置为空、非法URL或HTTPS证书不可信 |
| PAYMENT_SERVICE_DEPENDENCY_RISK_ENGINE_UNAVAILABLE | 503 | 风控引擎服务不可用，强制拦截高风险交易 |
| PAYMENT_SERVICE_PAYMENT_AMOUNT_MISMATCH | 400 | 支付请求金额与订单系统查询结果不一致 |

- **PAYMENT_SERVICE_CONFIG_CHANNEL_NOT_FOUND**（HTTP 500）：支付请求指定的渠道代码在配置中心不存在。常见原因：上线新渠道时遗漏在config-center中添加channel_config；配置灰度开关误关闭导致prod环境读取空配置。处理动作：查询config_center表channel_config WHERE channel_code = ? AND env = 'prod'；监控config_load_failure_total；搜索日志'channel not found in config'和'empty channel list'。

- **PAYMENT_SERVICE_CONFIG_CALLBACK_URL_INVALID**（HTTP 500）：渠道回调地址配置为空、非法URL或HTTPS证书不可信。常见原因：SRE手动编辑配置JSON时漏写scheme；Let's Encrypt证书过期未自动续签；回调域名解析指向内网IP。处理动作：curl -Iv https://$CALLBACK_URL 检查证书有效期；验证callback_url_regex匹配结果；搜索日志'invalid callback url'和'x509: certificate has expired'。

- **PAYMENT_SERVICE_DEPENDENCY_RISK_ENGINE_UNAVAILABLE**（HTTP 503）：风控引擎服务不可用，强制拦截高风险交易。常见原因：风控gRPC服务Pod全部CrashLoopBackOff；服务网格Sidecar未注入导致mTLS失败；限流规则误将risk-engine标记为unhealthy。处理动作：检查risk_engine_pod_status指标；执行istioctl proxy-status确认Sidecar状态；搜索日志'risk_engine_unavailable'和'mTLS handshake timeout'。

- **PAYMENT_SERVICE_PAYMENT_AMOUNT_MISMATCH**（HTTP 400）：支付请求金额与订单系统查询结果不一致。常见原因：订单服务缓存击穿导致返回旧金额；并发下单时库存扣减与金额计算未加锁；数据库主从延迟导致读到未提交金额。处理动作：检查order_cache_hit_rate与replication_lag_ms；监控payment_amount_diff_count；搜索日志'amount diff:'和'read stale order'。


### payment-service 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| PAYMENT_SERVICE_REFUND_EXCEED_ORIGINAL | 400 | 单次退款金额超过原始支付金额剩余可退额度 |
| PAYMENT_SERVICE_CALLBACK_DUPLICATED | 200 | 渠道重复推送同一回调，已按幂等逻辑忽略 |
| PAYMENT_SERVICE_PAYMENT_LOCK_TIMEOUT | 423 | 支付订单加锁失败（乐观锁/Redis锁超时） |
| PAYMENT_SERVICE_RECONCILIATION_FILE_MISSING | 500 | 预期对账文件未在指定路径生成或下载失败 |

- **PAYMENT_SERVICE_REFUND_EXCEED_ORIGINAL**（HTTP 400）：单次退款金额超过原始支付金额剩余可退额度。常见原因：未正确维护payment_order表的refunded_amount累计值；分布式事务回滚后未补偿更新可退余额；对账差异人工调账未同步更新余额。处理动作：SELECT SUM(refunded_amount), original_amount FROM payment_order WHERE id = ?；检查refund_balance_consistency_ratio指标；搜索日志'refund exceeds balance'。

- **PAYMENT_SERVICE_CALLBACK_DUPLICATED**（HTTP 200）：渠道重复推送同一回调，已按幂等逻辑忽略。常见原因：渠道侧网络抖动触发重发机制；支付网关未正确返回HTTP 200导致渠道持续重试。处理动作：检查callback_dedup_window_seconds配置；监控callback_duplicate_rate；搜索日志'duplicate callback'和'channel retry count > 1'。

- **PAYMENT_SERVICE_PAYMENT_LOCK_TIMEOUT**（HTTP 423）：支付订单加锁失败（乐观锁/Redis锁超时）。常见原因：高并发场景下Redis锁竞争激烈，lock_wait_timeout=100ms被频繁突破；订单状态变更SQL未走索引导致行锁持有过久。处理动作：检查redis_lock_wait_duration_seconds_p99；分析slow_query_log中UPDATE payment_order WHERE status = ?；搜索日志'failed to acquire lock'和'lock wait timeout'。

- **PAYMENT_SERVICE_RECONCILIATION_FILE_MISSING**（HTTP 500）：预期对账文件未在指定路径生成或下载失败。常见原因：SFTP服务器磁盘满导致文件写入失败；对账任务Cron表达式配置错误（如误设为0 0 30 * *）；OSS Bucket权限策略变更阻止GET操作。处理动作：df -h on sftp-server；检查cron_schedule_metrics；执行ossutil stat oss://bucket/path/；搜索日志'file not found at'和'PermissionDenied'。


### payment-service 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| PAYMENT_SERVICE_CHANNEL_CERT_EXPIRED | 500 | 调用支付渠道所需的SSL客户端证书已过期 |
| PAYMENT_SERVICE_PAYMENT_RATE_LIMIT_EXCEEDED | 429 | 单位时间内支付请求超过租户级/渠道级配额限制 |
| PAYMENT_SERVICE_CALLBACK_PARSE_ERROR | 400 | 支付渠道回调报文格式非法，无法反序列化 |

- **PAYMENT_SERVICE_CHANNEL_CERT_EXPIRED**（HTTP 500）：调用支付渠道所需的SSL客户端证书已过期。常见原因：证书由运维手工管理未接入自动轮换系统；证书有效期配置为1年但未设置提前30天告警。处理动作：openssl x509 -in /etc/certs/channel.pem -noout -dates；检查cert_expiration_days_remaining指标；搜索日志'certificate has expired'和'X509_V_ERR_CERT_HAS_EXPIRED'。

- **PAYMENT_SERVICE_PAYMENT_RATE_LIMIT_EXCEEDED**（HTTP 429）：单位时间内支付请求超过租户级/渠道级配额限制。常见原因：营销活动期间未动态扩容rate-limiting规则；多可用区部署共享同一Redis计数器但未做sharding。处理动作：检查rate_limit_quota_used_percent指标；验证redis_counter_key是否含zone_id前缀；搜索日志'rate limit exceeded for tenant'。

- **PAYMENT_SERVICE_CALLBACK_PARSE_ERROR**（HTTP 400）：支付渠道回调报文格式非法，无法反序列化。常见原因：渠道升级XML结构但未通知；回调Body被CDN gzip压缩而服务端未配置解压；特殊字符（如&、<）未转义导致XML解析失败。处理动作：检查callback_parse_error_total；curl -H 'Accept-Encoding: identity' $CALLBACK_URL；搜索日志'XML parse error'和'gzip compressed body'。



## inventory-service 错误码明细

### inventory-service 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| INV_SYNC_DELAY | 500 | 库存同步任务延迟 |
| INVENTORY_INSUFFICIENT_STOCK | 400 | 库存不足，无法完成扣减 |
| INVENTORY_DEDUCT_LOCK_TIMEOUT | 409 | 扣减时分布式锁获取超时 |
| INVENTORY_DEDUCT_IDEMPOTENCY_REJECTED | 409 | 幂等校验拒绝重复扣减请求 |

- **INV_SYNC_DELAY**（HTTP 500）：库存同步任务延迟。常见原因：MQ 消费堆积或数据库写入变慢。处理动作：查 MQ 堆积量与 inventory 写库耗时。

- **INVENTORY_INSUFFICIENT_STOCK**（HTTP 400）：库存不足，无法完成扣减。常见原因：商品实际可用库存 < 请求扣减量，且未开启预占或负库存模式。处理动作：查 metrics: inventory_stock_available{sku_id='xxx'}；检索日志关键字 'insufficient stock' 和 'available=\d+'。

- **INVENTORY_DEDUCT_LOCK_TIMEOUT**（HTTP 409）：扣减时分布式锁获取超时。常见原因：Redis 锁服务响应延迟 > 500ms 或锁 key 冲突导致重试耗尽（默认3次）。处理动作：检查 Redis P99 latency（redis_latency_ms{op='setex'}）；grep 日志 'acquire_lock_failed' + 'retry_count=3'。

- **INVENTORY_DEDUCT_IDEMPOTENCY_REJECTED**（HTTP 409）：幂等校验拒绝重复扣减请求。常见原因：同一 dedup_id 已成功执行过扣减，且结果缓存未过期（TTL=24h）。处理动作：查询 Redis key 'inv:dedup:<dedup_id>'；检查日志中 'idempotent_hit' 及对应 trace_id 的完整事务链路。


### inventory-service 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| INVENTORY_SYNC_FAILED_UPSTREAM_UNAVAILABLE | 503 | 库存同步失败：上游主数据服务不可用 |
| INVENTORY_REPLENISH_CONFIG_INVALID | 400 | 回补操作参数配置非法 |
| INVENTORY_LOCK_CONTENTION_HIGH | 429 | SKU 级别锁竞争过高，触发限流保护 |
| INVENTORY_OVERSELL_DETECTED | 400 | 检测到超卖行为（已售 > 可用 + 预占） |

- **INVENTORY_SYNC_FAILED_UPSTREAM_UNAVAILABLE**（HTTP 503）：库存同步失败：上游主数据服务不可用。常见原因：调用 wms-masterdata-service HTTP 5xx 达连续3次，触发熔断（Hystrix fallback enabled）。处理动作：查看 circuit_breaker_state{service='wms-masterdata-service'}；抓包确认出向请求是否被拦截或 DNS 解析失败。

- **INVENTORY_REPLENISH_CONFIG_INVALID**（HTTP 400）：回补操作参数配置非法。常见原因：replenish_strategy=auto 时未配置 min_stock_threshold 或阈值 ≤ 0。处理动作：检查 etcd path /inventory/config/replenish/{sku_id}；检索启动日志 'invalid replenish config' 和 'min_stock_threshold=0'。

- **INVENTORY_LOCK_CONTENTION_HIGH**（HTTP 429）：SKU 级别锁竞争过高，触发限流保护。常见原因：单 SKU 每秒锁请求 > 200 次（阈值由 inventory.lock.contention.threshold 配置）。处理动作：查指标 inventory_lock_wait_time_seconds_count{sku_id='xxx',quantile='0.99'}；搜索日志 'lock_contention_rejected' + 'wait_ms>100'。

- **INVENTORY_OVERSELL_DETECTED**（HTTP 400）：检测到超卖行为（已售 > 可用 + 预占）。常见原因：事务提交前未校验 preallocated 库存，或预占记录因 Redis 故障丢失。处理动作：比对数据库 inventory_snapshot.used 和 Redis hash inv:prealloc:{sku_id}；查日志 'oversell_alert' + 'delta=-[0-9]+'。


### inventory-service 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| INVENTORY_SYNC_RETRY_EXHAUSTED | 500 | 库存同步重试次数耗尽（默认5次）仍失败 |
| INVENTORY_DEDUCT_CONCURRENCY_VIOLATION | 409 | 并发扣减违反最终一致性约束（如跨仓汇总库存） |
| INVENTORY_REDIS_CONNECTION_BROKEN | 503 | Redis 连接池全部异常，无法访问库存缓存 |
| INVENTORY_SKU_NOT_FOUND_IN_CACHE | 404 | SKU 库存缓存缺失且未启用穿透保护 |

- **INVENTORY_SYNC_RETRY_EXHAUSTED**（HTTP 500）：库存同步重试次数耗尽（默认5次）仍失败。常见原因：WMS 接口返回 401（token 过期）或 500（DB 连接池满），且未被降级策略捕获。处理动作：检查 metrics inventory_sync_retry_total{result='failure',reason=~'401|500'}；检索失败 trace_id 对应的 'sync_retry=5' 日志行。

- **INVENTORY_DEDUCT_CONCURRENCY_VIOLATION**（HTTP 409）：并发扣减违反最终一致性约束（如跨仓汇总库存）。常见原因：多个 warehouse_id 同时扣减同一 virtual_sku，但汇总库存缓存未加全局锁或版本号校验。处理动作：查 Redis key inv:summary:{virtual_sku_id} 的 version 字段；grep 'concurrent_deduct_mismatch' + 'expected_v=[0-9]+'。

- **INVENTORY_REDIS_CONNECTION_BROKEN**（HTTP 503）：Redis 连接池全部异常，无法访问库存缓存。常见原因：JedisPool 中 active connections = maxTotal 且所有连接处于 broken 状态（SocketException 或 timeout）。处理动作：检查 jvm_thread_state{name='redis-pool-borrow'}；查日志 'Could not get a resource from the pool' 和 'redisConnectionBroken'。

- **INVENTORY_SKU_NOT_FOUND_IN_CACHE**（HTTP 404）：SKU 库存缓存缺失且未启用穿透保护。常见原因：缓存未命中 + DB 查询返回空 + cache_null_ttl=0（禁用空值缓存）。处理动作：查指标 cache_miss_rate{cache='redis',key='inv:stock:*'} > 0.8；检索 'sku_not_found_in_cache' + 'null_result_bypassed'。


### inventory-service 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| INVENTORY_VERSION_MISMATCH_ON_UPDATE | 409 | 库存更新时乐观锁版本不匹配 |
| INVENTORY_SYNC_TOPIC_NOT_FOUND | 500 | Kafka 同步 Topic 不存在或 ACL 拒绝访问 |
| INVENTORY_PREALLOC_EXPIRED | 400 | 预占库存已过期，无法用于扣减 |
| INVENTORY_DB_TRANSACTION_TIMEOUT | 500 | 库存 DB 事务执行超时（> 3s） |

- **INVENTORY_VERSION_MISMATCH_ON_UPDATE**（HTTP 409）：库存更新时乐观锁版本不匹配。常见原因：DB 表 inventory_item.version 字段与请求携带 version 不一致（并发修改或脏读）。处理动作：查数据库 inventory_item WHERE sku_id='xxx' AND version=<req_version>；日志中搜索 'version_mismatch' + 'db_version=[0-9]+'。

- **INVENTORY_SYNC_TOPIC_NOT_FOUND**（HTTP 500）：Kafka 同步 Topic 不存在或 ACL 拒绝访问。常见原因：kafka.topic.inventory.sync 配置的 topic 在集群中不存在，或 service-account 无 Describe 权限。处理动作：执行 kafka-topics.sh --list --bootstrap-server xxx | grep 'inventory.sync'；查日志 'org.apache.kafka.common.errors.UnknownTopicOrPartitionException'。

- **INVENTORY_PREALLOC_EXPIRED**（HTTP 400）：预占库存已过期，无法用于扣减。常见原因：Redis 中 prealloc key TTL 耗尽（默认30m），但业务未及时刷新或确认。处理动作：查 Redis TTL inv:prealloc:{sku_id}:{order_id}；日志中过滤 'prealloc_expired' + 'ttl_ms<0'。

- **INVENTORY_DB_TRANSACTION_TIMEOUT**（HTTP 500）：库存 DB 事务执行超时（> 3s）。常见原因：MySQL innodb_lock_wait_timeout=3s 触发 rollback，常见于长事务阻塞或索引缺失。处理动作：查 MySQL slow_log 中 'inventory_item' UPDATE/INSERT；监控指标 mysql_innodb_row_lock_time_avg > 500。


### inventory-service 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| INVENTORY_CONFIG_MISSING_WAREHOUSE_MAPPING | 500 | 仓库映射配置缺失，无法路由库存操作 |
| INVENTORY_RATE_LIMIT_EXCEEDED | 429 | 单用户/单 SKU 请求频次超过配额 |
| INVENTORY_SYNC_SCHEMA_MISMATCH | 500 | 库存同步时字段 schema 不兼容（如 WMS 返回 quantity 字段为 string） |

- **INVENTORY_CONFIG_MISSING_WAREHOUSE_MAPPING**（HTTP 500）：仓库映射配置缺失，无法路由库存操作。常见原因：etcd 路径 /inventory/warehouse/mapping/{sku_id} 为空，且 fallback_warehouse_id 未配置。处理动作：curl -s http://etcd:2379/v2/keys/inventory/warehouse/mapping/xxx；查启动日志 'warehouse_mapping_not_found' + 'fallback_warehouse_id=null'。

- **INVENTORY_RATE_LIMIT_EXCEEDED**（HTTP 429）：单用户/单 SKU 请求频次超过配额。常见原因：令牌桶算法中 rate_limit_config{user_id='u123',type='deduct'} 的 QPS=10 被突破，且 burst=20 已耗尽。处理动作：查指标 rate_limit_remaining{user_id='u123',type='deduct'} == 0；日志中 'rate_limited' + 'burst_used=true'。

- **INVENTORY_SYNC_SCHEMA_MISMATCH**（HTTP 500）：库存同步时字段 schema 不兼容（如 WMS 返回 quantity 字段为 string）。常见原因：WMS 接口响应 JSON 中 quantity 字段类型从 number 变更为 string，Jackson 反序列化失败。处理动作：抓取同步请求响应 body；查日志 'JsonMappingException' + 'quantity' + 'Cannot deserialize instance'。



## search-service 错误码明细

### search-service 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| SEARCH_INDEX_STALE | 503 | 搜索索引滞后，结果可能过期 |
| SEARCH_INDEX_NOT_FOUND | 404 | 请求的索引不存在于 Elasticsearch 集群中 |
| SEARCH_QUERY_TIMEOUT | 408 | Elasticsearch 查询执行超时（超过 client 设置的 timeout） |
| SEARCH_NO_RESULTS | 200 | 查询成功但返回空结果集（非错误，但需业务侧感知） |

- **SEARCH_INDEX_STALE**（HTTP 503）：搜索索引滞后，结果可能过期。常见原因：ES 写入延迟或同步任务失败。处理动作：查 ES 集群健康度与同步任务日志。

- **SEARCH_INDEX_NOT_FOUND**（HTTP 404）：请求的索引不存在于 Elasticsearch 集群中。常见原因：索引名拼写错误、索引未按预期创建（如初始化 Job 失败或灰度环境未同步）、索引别名配置缺失。处理动作：检查 ES _cat/indices?v 输出中是否存在对应 index name；搜索日志关键字 'index_not_found_exception'；核对 deployment manifest 中 index_template 和 init_job 状态。

- **SEARCH_QUERY_TIMEOUT**（HTTP 408）：Elasticsearch 查询执行超时（超过 client 设置的 timeout）。常见原因：查询 DSL 过于复杂（如 deep pagination + script_score）、目标分片负载过高、网络 RTT 波动导致 cumulative timeout 触发。处理动作：查看 ES slowlog 中耗时 >95th percentile 的 query；监控指标 elasticsearch_search_query_total{status=~"timeout"}；检查客户端 request_timeout_ms 配置是否合理。

- **SEARCH_NO_RESULTS**（HTTP 200）：查询成功但返回空结果集（非错误，但需业务侧感知）。常见原因：用户输入关键词无匹配文档、过滤条件过严（如 timestamp range 超出数据写入窗口）、同义词扩展后仍无命中。处理动作：检查 query_rewrite 日志中 expanded_terms 字段；比对 _search?explain=true 返回的 explain 结果；验证 filter DSL 是否误含 must_not 或 range 越界。


### search-service 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| SEARCH_ES_CLUSTER_UNAVAILABLE | 503 | Elasticsearch 集群整体不可用（主节点失联、全部 data 节点离线或 cluster_health.status=red） |
| SEARCH_ES_SHARD_FAILURE | 500 | Elasticsearch 查询过程中部分分片返回失败（如 read_only_allow_delete、corrupted shard） |
| SEARCH_CONFIG_INVALID_SYNONYM_RULE | 400 | 同义词规则配置格式非法或加载失败 |
| SEARCH_DEPENDENCY_KAFKA_TOPIC_MISSING | 503 | 搜索服务依赖的 Kafka topic（如 search-index-update）不存在或未授权访问 |

- **SEARCH_ES_CLUSTER_UNAVAILABLE**（HTTP 503）：Elasticsearch 集群整体不可用（主节点失联、全部 data 节点离线或 cluster_health.status=red）。常见原因：ES master 节点全部宕机、跨可用区网络分区、K8s StatefulSet Pod 持续 CrashLoopBackOff（OOMKilled）。处理动作：调用 ES _cluster/health?pretty 检查 status 字段；查看 kubectl get pods -n es -o wide 确认所有节点 Ready 状态；搜索日志关键字 'master_not_discovered_exception' 或 'no living connections'。

- **SEARCH_ES_SHARD_FAILURE**（HTTP 500）：Elasticsearch 查询过程中部分分片返回失败（如 read_only_allow_delete、corrupted shard）。常见原因：磁盘满触发只读锁、shard corruption（因异常关机或存储故障）、分片分配被手动禁用（cluster.routing.allocation.enable=none）。处理动作：执行 _cat/allocation?v&h=node,shards,disk.used_percent,disk.avail；检查 _cat/shards?v&s=state；搜索日志关键字 'shard_failed' 或 'read_only_allow_delete'。

- **SEARCH_CONFIG_INVALID_SYNONYM_RULE**（HTTP 400）：同义词规则配置格式非法或加载失败。常见原因：synonym.txt 文件存在 UTF-8 BOM 头、规则行包含非法字符（如未转义的逗号）、规则超长（>1MB）触发 ES ingest pipeline 解析拒绝。处理动作：curl -X GET 'http://es:9200/_ingest/pipeline/synonym_pipeline' 验证定义；检查 configmap mount 内容及文件编码；搜索 search-service 启动日志中 'Failed to load synonym file'。

- **SEARCH_DEPENDENCY_KAFKA_TOPIC_MISSING**（HTTP 503）：搜索服务依赖的 Kafka topic（如 search-index-update）不存在或未授权访问。常见原因：topic 未在 Kafka 集群中创建、ACL 权限未授予 service account、topic 名称与配置中心配置不一致（如 env suffix 错配）。处理动作：执行 kafka-topics.sh --bootstrap-server $BROKER --list | grep search-index-update；检查 consumer group 描述输出中 AUTHORIZATION_FAILED；搜索 search-service 日志关键字 'UnknownTopicOrPartitionException' 或 'TopicAuthorizationException'。


### search-service 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| SEARCH_ROUTING_KEY_MISMATCH | 400 | 请求中指定的 routing key 与索引文档实际 routing 不匹配，导致查询漏数据 |
| SEARCH_CONCURRENT_REQUEST_LIMIT_EXCEEDED | 429 | 单实例 QPS 超过熔断阈值（基于令牌桶或滑动窗口计数器） |
| SEARCH_IDEMPOTENCY_TOKEN_EXPIRED | 409 | 幂等操作 token 已过期（如去重缓存 TTL 到期），无法保证结果一致性 |
| SEARCH_IDEMPOTENCY_CACHE_FULL | 503 | 幂等性缓存（Redis）达到 maxmemory 且 noeviction 策略启用，拒绝新 token 写入 |

- **SEARCH_ROUTING_KEY_MISMATCH**（HTTP 400）：请求中指定的 routing key 与索引文档实际 routing 不匹配，导致查询漏数据。常见原因：客户端传入错误 routing 值（如 user_id 为空字符串）、ES mapping 中 routing.required=false 导致写入未强制路由、多租户场景 tenant_id 提取逻辑变更未同步。处理动作：比对 _search?q=_routing:xxx 返回结果与无 routing 查询差异；检查 index mapping 中 'routing' 相关设置；搜索日志中 'routing_mismatch_warning' 或 'skipped_shard_due_to_routing'。

- **SEARCH_CONCURRENT_REQUEST_LIMIT_EXCEEDED**（HTTP 429）：单实例 QPS 超过熔断阈值（基于令牌桶或滑动窗口计数器）。常见原因：突发流量冲击（如营销活动）、客户端未实现退避重试、sidecar proxy（如 Envoy）限流配置与服务端不一致。处理动作：查看 metrics endpoint /metrics 中 search_concurrent_requests_current；检查 Envoy access log 中 x-envoy-ratelimited header；确认 rate_limit_config.yaml 中 burst_capacity 是否过小。

- **SEARCH_IDEMPOTENCY_TOKEN_EXPIRED**（HTTP 409）：幂等操作 token 已过期（如去重缓存 TTL 到期），无法保证结果一致性。常见原因：Redis 缓存过期时间（idempotency_ttl_sec）配置过短（<30s）、时钟漂移导致本地时间与 Redis 时间不一致、token 被主动 purge。处理动作：执行 redis-cli GET idempotency:token_xxx 检查 TTL；比对 search-service 与 redis-server 的系统时间差（ntpstat）；搜索日志关键字 'idempotency_token_expired' 或 'cache_miss_on_idempotency_check'。

- **SEARCH_IDEMPOTENCY_CACHE_FULL**（HTTP 503）：幂等性缓存（Redis）达到 maxmemory 且 noeviction 策略启用，拒绝新 token 写入。常见原因：Redis maxmemory 设置过小、eviction-policy 配置为 noeviction、大量短生命周期 token 未及时清理（如客户端未调用 cleanup 接口）。处理动作：redis-cli info memory | grep -E 'used_memory|maxmemory|mem_policy'；检查 search-service 启动参数中 idempotency.redis.eviction_policy；搜索日志关键字 'OOM command not allowed when used memory' 或 'idempotency_cache_rejected'。


### search-service 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| SEARCH_ANALYZER_NOT_FOUND | 400 | 查询请求中指定的 analyzer 在索引 mapping 中未定义 |
| SEARCH_FIELD_MAPPING_MISMATCH | 400 | 查询字段类型与索引 mapping 类型不兼容（如对 text 字段执行 range 查询） |
| SEARCH_AGGREGATION_DEPTH_EXCEEDED | 400 | 聚合嵌套层级超过最大限制（默认 10 层），ES 拒绝执行 |
| SEARCH_SUGGESTION_CONTEXT_MISSING | 400 | 使用 completion suggester 时未提供必需的 context（如 category、geo_location） |

- **SEARCH_ANALYZER_NOT_FOUND**（HTTP 400）：查询请求中指定的 analyzer 在索引 mapping 中未定义。常见原因：mapping 更新未生效（如 PUT mapping 时未加 update_all_types）、analyzer 名称大小写错误（如 'ik_smart' 写成 'IK_SMART'）、自定义 analyzer 依赖插件未安装到所有 ES 节点。处理动作：GET /my_index/_mapping?pretty 查看 analyzers 定义；执行 _analyze?analyzer=xxx 测试解析；检查 ES node logs 中 'failed to find analyzer' 或 'plugin is not installed'。

- **SEARCH_FIELD_MAPPING_MISMATCH**（HTTP 400）：查询字段类型与索引 mapping 类型不兼容（如对 text 字段执行 range 查询）。常见原因：mapping 设计缺陷（date 字段误设为 keyword）、动态 mapping 开启导致字段类型自动推断错误、多版本数据迁移后旧字段残留。处理动作：GET /my_index/_mapping/field/my_field？pretty 查看 type 和 fields；检查 query DSL 中是否对 my_field 使用了不支持的 operator；搜索 ES 日志关键字 'illegal_argument_exception.*mapper.*cannot be cast'。

- **SEARCH_AGGREGATION_DEPTH_EXCEEDED**（HTTP 400）：聚合嵌套层级超过最大限制（默认 10 层），ES 拒绝执行。常见原因：前端生成 DSL 时递归构造 agg 未加深度控制、模板引擎变量注入错误导致 agg 重复嵌套、A/B 测试分流逻辑 bug 引入冗余 agg。处理动作：打印请求 DSL 并统计 aggregations 对象嵌套层数；检查 search-service 中 AggDSLBuilder.maxDepth 配置；搜索日志关键字 'aggregation_depth_exceeded' 或 'too_deep_aggregation'。

- **SEARCH_SUGGESTION_CONTEXT_MISSING**（HTTP 400）：使用 completion suggester 时未提供必需的 context（如 category、geo_location）。常见原因：客户端未在 suggest 请求中携带 context 参数、context mapping 未在索引创建时声明、context 名称与 mapping 定义不一致（如 mapping 定义为 'user_type'，请求传 'role'）。处理动作：GET /my_index/_mapping 查看 completion field 的 contexts 定义；检查 suggest 请求 body 中 context 字段是否缺失；搜索日志关键字 'missing_context_for_suggestion' 或 'context_mapping_not_found'。


### search-service 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| SEARCH_REPLICA_UNSYNCED | 500 | 查询路由到未同步完成的 replica 分片，返回可能陈旧的结果 |
| SEARCH_CONFIG_INVALID_DATE_FORMAT | 400 | 日期格式配置（如 date_detection、dynamic_date_formats）与实际数据不兼容 |
| SEARCH_DEPENDENCY_OPENSEARCH_MIGRATION_IN_PROGRESS | 503 | 搜索服务正处于 OpenSearch 迁移灰度阶段，部分流量路由异常 |

- **SEARCH_REPLICA_UNSYNCED**（HTTP 500）：查询路由到未同步完成的 replica 分片，返回可能陈旧的结果。常见原因：ES 集群高负载导致 replication lag >60s、network partition 导致 primary 与 replica 间 ACK 超时、replica allocation 被临时禁用后恢复中。处理动作：执行 _cat/shards?v&s=replica_lag.ms；检查 _cluster/settings 中 indices.recovery.max_bytes_per_sec；监控指标 elasticsearch_indices_docs_count{shard_state="unassigned"}。

- **SEARCH_CONFIG_INVALID_DATE_FORMAT**（HTTP 400）：日期格式配置（如 date_detection、dynamic_date_formats）与实际数据不兼容。常见原因：data 中混入非 ISO 格式时间戳（如 '2023/01/01'）、dynamic_date_formats 未包含自定义格式、date_mapping 中 format 字段遗漏 'strict_date_optional_time'。处理动作：GET /my_index/_mapping 查看 date field format；用 _validate/query 测试 sample date string；搜索 ES 日志关键字 'failed to parse date field' 或 'invalid date format pattern'。

- **SEARCH_DEPENDENCY_OPENSEARCH_MIGRATION_IN_PROGRESS**（HTTP 503）：搜索服务正处于 OpenSearch 迁移灰度阶段，部分流量路由异常。常见原因：Feature flag 'opensearch_migration' 启用但 target cluster 未就绪、蓝绿路由权重配置错误（如 100% 流量切至未健康集群）、migration coordinator service 不可用。处理动作：curl -s http://coordinator:8080/api/v1/migration/status 获取当前 phase 和 health；检查 istio virtualservice 中 opensearch route weight；搜索 coordinator 日志关键字 'migration_phase_transition_failed' 或 'target_cluster_unhealthy'。



## report-service 错误码明细

### report-service 明细（1/1）

| 错误码 | HTTP | 含义 |
|---|---|---|
| REPORT_SNAPSHOT_MISSING | 500 | 报表快照缺失 |

- **REPORT_SNAPSHOT_MISSING**（HTTP 500）：报表快照缺失。常见原因：夜间跑批失败或磁盘 inode 耗尽。处理动作：先确认磁盘 inode，再用昨日快照兜底。



## user-service 错误码明细

### user-service 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| USER_REGISTRATION_RATE_LIMIT_EXCEEDED | 429 | 用户注册请求超出限流阈值 |
| USER_LOGIN_INVALID_CREDENTIALS | 401 | 用户名或密码错误 |
| USER_PROFILE_NOT_FOUND | 404 | 用户资料不存在 |
| USER_ACCOUNT_DISABLED | 403 | 账号已被管理员禁用 |

- **USER_REGISTRATION_RATE_LIMIT_EXCEEDED**（HTTP 429）：用户注册请求超出限流阈值。常见原因：Redis 限流计数器服务不可用，或 rate-limiting 配置中 window_size 设置过小（如 60s 内仅允许 1 次）。处理动作：检查 redis_cluster_up{job='redis-exporter'} == 1；在日志中搜索 'rate_limit_key:reg_ip:' 和 'ERR RedisConnectionError'。

- **USER_LOGIN_INVALID_CREDENTIALS**（HTTP 401）：用户名或密码错误。常见原因：密码比对时 BCryptPasswordEncoder 版本升级未同步 salt 迁移策略，或数据库 credential_hash 字段被意外截断为 60 字符。处理动作：查 user_credential table 中 hash 长度是否全为 60；grep -r 'BCrypt.matches' /opt/app/logs/auth/*.log | grep 'false' | tail -20。

- **USER_PROFILE_NOT_FOUND**（HTTP 404）：用户资料不存在。常见原因：user_profile 表与 user_core 表主键未级联删除，或 CDC 同步延迟导致 profile 数据未写入。处理动作：执行 SELECT COUNT(*) FROM user_profile WHERE user_id = 'xxx'; 检查 debezium_connect_worker_status{connector='mysql-user-profile'} == 1。

- **USER_ACCOUNT_DISABLED**（HTTP 403）：账号已被管理员禁用。常见原因：account_status 字段值为 'DISABLED'，但 authz-cache 中未及时失效（TTL=3600s 且无主动 purge）。处理动作：curl -s 'http://authz-cache:8080/cache/status?uid=xxx' | jq '.status'；检查 redis_keys_total{key='authz:uid:*'} > 0。


### user-service 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| USER_EMAIL_ALREADY_BOUND | 409 | 邮箱已被其他账号绑定 |
| USER_REGISTRATION_IDEMPOTENCY_CONFLICT | 409 | 重复提交注册请求，幂等键已存在 |
| USER_LOGIN_CONCURRENT_SESSION_LIMIT_EXCEEDED | 429 | 同一用户并发登录会话数超限 |
| USER_PROFILE_UPDATE_CONCURRENCY_CONFLICT | 409 | 资料更新因乐观锁版本冲突失败 |

- **USER_EMAIL_ALREADY_BOUND**（HTTP 409）：邮箱已被其他账号绑定。常见原因：唯一索引 uk_email_on_user_profile 缺失或被误删，或 MySQL binlog row_image=MINIMAL 导致唯一约束校验失效。处理动作：SHOW CREATE TABLE user_profile；检查 mysql_global_status_handler_commit{job='mysqld-exporter'} 增速异常。

- **USER_REGISTRATION_IDEMPOTENCY_CONFLICT**（HTTP 409）：重复提交注册请求，幂等键已存在。常见原因：客户端未携带 X-Idempotency-Key，或幂等表 idempotent_registry 的唯一索引 (key, status) 中 status 允许 NULL 导致重复插入。处理动作：检查请求头是否含 X-Idempotency-Key；SELECT * FROM idempotent_registry WHERE key = 'xxx' AND status IS NOT NULL。

- **USER_LOGIN_CONCURRENT_SESSION_LIMIT_EXCEEDED**（HTTP 429）：同一用户并发登录会话数超限。常见原因：session_max_count 配置项在 configmap 中被覆盖为 1（应为 5），或 session-store Redis 连接池耗尽（max_active=8 已满）。处理动作：kubectl get cm app-config -o yaml | yq e '.data.session_max_count'；检查 redis_pool_used_connections{pool='session'} == redis_pool_max_connections{pool='session'}。

- **USER_PROFILE_UPDATE_CONCURRENCY_CONFLICT**（HTTP 409）：资料更新因乐观锁版本冲突失败。常见原因：UPDATE user_profile SET ... WHERE id = ? AND version = ? 执行时 version 不匹配，常见于前端多次快速点击保存。处理动作：查日志关键字 'OptimisticLockException' 或 'version mismatch'；监控 metric user_profile_update_retry_count_total{result='conflict'}。


### user-service 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| USER_AUTH_JWT_SIGNING_KEY_UNAVAILABLE | 500 | JWT 签发时无法获取签名密钥 |
| USER_THIRD_PARTY_OAUTH_PROVIDER_UNREACHABLE | 503 | 第三方 OAuth 提供商（如微信、GitHub）调用超时或拒绝连接 |
| USER_PASSWORD_RESET_TOKEN_EXPIRED | 410 | 重置密码 Token 已过期 |
| USER_PHONE_NUMBER_INVALID_FORMAT | 400 | 手机号格式不合法 |

- **USER_AUTH_JWT_SIGNING_KEY_UNAVAILABLE**（HTTP 500）：JWT 签发时无法获取签名密钥。常见原因：Vault kv/v2 路径 secret/user/jwt-key 返回 403，因 auth-method token 过期；或 KMS 加密密钥 alias/user-jwt-signing-key 被禁用。处理动作：curl -H "X-Vault-Token: $(cat /vault/token)" http://vault:8200/v1/secret/data/user/jwt-key；检查 aws_kms_key_state{name='alias/user-jwt-signing-key'} == 0。

- **USER_THIRD_PARTY_OAUTH_PROVIDER_UNREACHABLE**（HTTP 503）：第三方 OAuth 提供商（如微信、GitHub）调用超时或拒绝连接。常见原因：出口代理配置错误（egress-proxy port 8081 被防火墙拦截），或 /etc/resolv.conf nameserver 指向的 DNS 服务宕机。处理动作：kubectl exec -it pod/user-svc -- curl -v --connect-timeout 3 https://api.weixin.qq.com；检查 core_dns_up{job='coredns'} == 0。

- **USER_PASSWORD_RESET_TOKEN_EXPIRED**（HTTP 410）：重置密码 Token 已过期。常见原因：token_ttl_seconds 配置项在 Spring Boot Config Server 中被设为 180（3分钟），但前端未及时引导用户操作。处理动作：kubectl get cm config-server-data -o yaml | yq e '.data.application.yml | .user.password.reset.token_ttl_seconds'；查日志 'reset_token_expired' + 'exp='。

- **USER_PHONE_NUMBER_INVALID_FORMAT**（HTTP 400）：手机号格式不合法。常见原因：libphonenumber-java 版本 8.12.17 存在 E.164 格式解析 bug，将 +8613800138000 误判为无效。处理动作：运行 java -cp /app/lib/libphonenumber-*.jar com.google.i18n.phonenumbers.demo.NumberParseExceptionDemo '+8613800138000'；检查 logs/*.log | grep 'PhoneNumberUtil.parse' | grep 'false'。


### user-service 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| USER_AVATAR_UPLOAD_SIZE_EXCEEDED | 413 | 头像文件超过最大允许尺寸 |
| USER_REGISTRATION_SMS_SEND_FAILED | 502 | 注册短信发送失败 |
| USER_SOCIAL_BIND_ALREADY_EXISTS | 409 | 第三方社交账号已被绑定到其他用户 |
| USER_MFA_VERIFICATION_REQUIRED | 401 | 登录需完成 MFA 二次验证 |

- **USER_AVATAR_UPLOAD_SIZE_EXCEEDED**（HTTP 413）：头像文件超过最大允许尺寸。常见原因：Nginx ingress controller 的 annotation nginx.ingress.kubernetes.io/proxy-body-size 设为 1m，但业务要求支持 5MB。处理动作：kubectl get ingress user-ingress -o yaml | yq e '.metadata.annotations."nginx.ingress.kubernetes.io/proxy-body-size"'；检查 nginx_ingress_controller_request_size_bytes_sum{controller_class='nginx'} > 5000000。

- **USER_REGISTRATION_SMS_SEND_FAILED**（HTTP 502）：注册短信发送失败。常见原因：短信网关上游 API 返回 503，因阿里云 SMS service quota 超限（当日调用量达 10000 次上限），且 fallback 邮件通道未启用。处理动作：curl -s 'https://sms.aliyuncs.com/?Action=QuerySendDetails&...'; 检查 aliyun_sms_daily_quota_used_percent > 95。

- **USER_SOCIAL_BIND_ALREADY_EXISTS**（HTTP 409）：第三方社交账号已被绑定到其他用户。常见原因：social_bind 表缺少联合唯一索引 (provider, provider_user_id)，导致相同微信 openid 绑定多个本地 uid。处理动作：SHOW INDEX FROM social_bind WHERE Key_name = 'uk_provider_pid'；SELECT provider, provider_user_id, COUNT(*) c FROM social_bind GROUP BY provider, provider_user_id HAVING c > 1。

- **USER_MFA_VERIFICATION_REQUIRED**（HTTP 401）：登录需完成 MFA 二次验证。常见原因：MFA 策略配置为 'ALWAYS'，但 TOTP 密钥未生成（mfa_secret 字段为空），且未触发初始化流程。处理动作：SELECT mfa_enabled, mfa_secret FROM user_security WHERE user_id = 'xxx'；查日志 'mfa_required_but_not_setup'。


### user-service 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| USER_DATA_CONSISTENCY_CHECK_FAILED | 500 | 用户核心数据跨库校验不一致 |
| USER_PASSWORD_COMPLEXITY_VIOLATED | 400 | 密码不符合复杂度策略 |

- **USER_DATA_CONSISTENCY_CHECK_FAILED**（HTTP 500）：用户核心数据跨库校验不一致。常见原因：user_core（MySQL）与 user_profile（PostgreSQL）中 email 字段值不同，由 Kafka 消费延迟或死信队列堆积导致。处理动作：SELECT u.email, p.email FROM user_core u JOIN user_profile p ON u.id=p.user_id WHERE u.email != p.email LIMIT 5；检查 kafka_consumer_lag{topic='user-profile-upsert'} > 10000。

- **USER_PASSWORD_COMPLEXITY_VIOLATED**（HTTP 400）：密码不符合复杂度策略。常见原因：正则表达式配置项 password_policy_regex 在 ConfigMap 中被错误修改为 '^.{8,}$'（缺失大小写字母+数字要求），且未做配置热加载。处理动作：kubectl get cm app-config -o yaml | yq e '.data.password_policy_regex'；测试 POST /api/v1/users/password-policy with '12345678'。



## 通用 错误码明细

### 通用 明细（1/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GEN_INVALID_PARAM | 400 | 请求参数格式或语义校验失败 |
| GEN_RATE_LIMIT_EXCEEDED | 429 | 当前请求被限流策略拒绝 |
| GEN_CIRCUIT_BREAKER_OPEN | 503 | 下游服务熔断器处于开启状态，拒绝转发请求 |
| GEN_TIMEOUT_EXCEEDED | 504 | 请求在链路中某环节超时（含网关、RPC、DB 等） |

- **GEN_INVALID_PARAM**（HTTP 400）：请求参数格式或语义校验失败。常见原因：客户端传入空字符串、非法枚举值、JSON 结构嵌套过深（>16 层）或 timestamp 超出 1970–2100 时间范围。处理动作：检查 access_log 中 'param_validation_failed' 日志；监控指标 gen_param_error_rate{service=~'.+'} > 0.5%。

- **GEN_RATE_LIMIT_EXCEEDED**（HTTP 429）：当前请求被限流策略拒绝。常见原因：网关层 rate_limit_config.yaml 中 per_ip QPS 阈值配置为 5，但压测流量突发至 200 QPS；或 Redis 限流计数器 key 过期时间误设为 1ms 导致频繁重置。处理动作：查看 gateway_metrics{metric='rate_limit_rejected_total'}；检查 etcd /config/rate_limit/ 下对应服务配置版本与生效时间。

- **GEN_CIRCUIT_BREAKER_OPEN**（HTTP 503）：下游服务熔断器处于开启状态，拒绝转发请求。常见原因：依赖服务连续 10s 内错误率超 50%（默认阈值），且 circuit_breaker_config.json 中 failure_threshold=5 未对齐实际 SLA；或 Hystrix/Sentinel 配置中心配置未推送至实例。处理动作：查询熔断仪表盘 circuit_breaker_state{target_service='user-svc'} == 1；检查 config-center logs 中 'sentinel_rule_push_success' 是否缺失最近 5 分钟日志。

- **GEN_TIMEOUT_EXCEEDED**（HTTP 504）：请求在链路中某环节超时（含网关、RPC、DB 等）。常见原因：Feign client connectTimeout=1000ms 但下游 DB 连接池耗尽导致 TCP SYN 等待超 3s；或 SkyWalking trace 中 rpc_timeout_ms 标签值恒为 3000，但服务端实际处理需 8s。处理动作：筛选 skywalking_trace_log 中 duration_ms > 3000 AND tag_rpc_timeout_ms=3000；检查 target-service 的 thread_pool_active_count{pool='db-executor'} > 95。


### 通用 明细（2/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GEN_SERIALIZATION_FAILED | 500 | 序列化/反序列化过程异常（JSON/Protobuf/Kryo） |
| GEN_DB_CONNECTION_UNAVAILABLE | 503 | 无法从连接池获取可用数据库连接 |
| GEN_CONFIG_MISMATCH | 500 | 运行时配置与预期不一致，触发安全降级或拒绝服务 |
| GEN_DEPENDENCY_UNREACHABLE | 503 | 关键依赖服务不可达（HTTP 5xx、TCP 连接拒绝、gRPC UNAVAILABLE） |

- **GEN_SERIALIZATION_FAILED**（HTTP 500）：序列化/反序列化过程异常（JSON/Protobuf/Kryo）。常见原因：Protobuf schema 版本不兼容：消费者使用 v2.3.0 解析 v2.4.0 新增的 optional 字段；或 Jackson ObjectMapper 注册了自定义 StdDeserializer 但未处理 null 值导致 NPE。处理动作：grep -r 'SerializationException' in application-*.log；检查 metrics jackson_deserialize_error_total{class='com.example.Order'} > 0。

- **GEN_DB_CONNECTION_UNAVAILABLE**（HTTP 503）：无法从连接池获取可用数据库连接。常见原因：HikariCP maxPoolSize=10 但慢 SQL 持有连接超 30s；或数据库主库 DNS 解析失败（CoreDNS 返回 NXDOMAIN），导致所有连接尝试 resolve 失败。处理动作：观察 hikari_pool_active_connections{pool='primary'} == hikari_pool_max_size；检查 corefile 日志中 'NXDOMAIN' 出现频率及对应 domain。

- **GEN_CONFIG_MISMATCH**（HTTP 500）：运行时配置与预期不一致，触发安全降级或拒绝服务。常见原因：feature_toggle.yaml 中 payment_method_whitelist: [alipay, wechat] 但灰度环境误写为 ['alipay', 'wechat_pay']；或 Nacos 配置 dataId=auth.jwt.issuer 缺失，应用启动时 fallback 值为空字符串导致 JWT 签名验证失败。处理动作：执行 curl -s http://localhost:8080/actuator/configprops | jq '.[] | select(.prefix=="feature-toggle")'；检查 nacos-client.log 中 'dataId=auth.jwt.issuer not found'。

- **GEN_DEPENDENCY_UNREACHABLE**（HTTP 503）：关键依赖服务不可达（HTTP 5xx、TCP 连接拒绝、gRPC UNAVAILABLE）。常见原因：Consul service health check 脚本返回 0 但实际 HTTP 探针路径 /health 返回 502；或 Istio Sidecar 中 outbound cluster 'redis-primary' 的 outlier_detection.consecutive_5xx=1 误配为 0 导致故障未被摘除。处理动作：查询 consul_health_checks{service='order-svc', status!='passing'}；检查 istio-proxy stats | grep 'cluster.outbound|redis-primary|upstream_rq_5xx'。


### 通用 明细（3/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GEN_SECRET_LOADING_FAILED | 500 | 密钥/证书加载失败（Vault、KMS、本地文件） |
| GEN_CONCURRENT_MODIFICATION | 409 | 并发更新冲突（乐观锁校验失败） |
| GEN_IDEMPOTENCY_KEY_EXPIRED | 400 | 幂等 Key 已过期，无法校验重复请求 |
| GEN_IDEMPOTENCY_KEY_CONFLICT | 409 | 同一幂等 Key 对应多个不兼容的操作（如创建 vs 删除） |

- **GEN_SECRET_LOADING_FAILED**（HTTP 500）：密钥/证书加载失败（Vault、KMS、本地文件）。常见原因：Vault kv-v2 engine 中 secret/data/app/prod/db-password 路径权限不足（token 无 read 权限）；或 KMS Decrypt API 因 region 配置错误（cn-north-1 vs cn-northwest-1）返回 InvalidRegionID。处理动作：检查 vault-audit.log 中 'path=secret/data/app/prod/db-password' 的 permission_denied 记录；验证 aws kms decrypt --key-id xxx --region cn-north-1 命令返回。

- **GEN_CONCURRENT_MODIFICATION**（HTTP 409）：并发更新冲突（乐观锁校验失败）。常见原因：MySQL UPDATE ... WHERE version = ? 影响行数为 0；或 Redis Lua 脚本中 GETSET version_key 新旧值比对失败，因两个请求几乎同时读取到相同初始 version。处理动作：检查 db_slow_query_log 中 'UPDATE.*WHERE.*version' 语句的 Rows_affected=0 频次；监控 redis_eval_script_errors_total{script='incr_if_match'} > 10/min。

- **GEN_IDEMPOTENCY_KEY_EXPIRED**（HTTP 400）：幂等 Key 已过期，无法校验重复请求。常见原因：Redis 幂等 Key TTL 误设为 60s，但业务流程最长耗时 120s；或集群模式下 KEYS 命令被禁用导致 cleanup job 无法扫描过期 key。处理动作：执行 redis-cli --scan --pattern 'idempotent:*' | xargs -I{} redis-cli ttl {} | awk '$1 < 30 {print}'；检查 idempotency_cleanup_job_last_duration_seconds > 300。

- **GEN_IDEMPOTENCY_KEY_CONFLICT**（HTTP 409）：同一幂等 Key 对应多个不兼容的操作（如创建 vs 删除）。常见原因：前端重复提交时携带相同 idempotency-key 但 payload 中 action 字段分别为 'create' 和 'cancel'；或 Kafka 消费者重试导致同一条消息被处理两次，且消息体中 operation_id 不变但 business_type 变更。处理动作：检索 kafka_consumer_log 中 'idempotent_conflict' 关键字；检查 mysql.idempotent_record 表中 (key, operation_type) 组合唯一索引冲突日志。


### 通用 明细（4/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GEN_CACHE_STALE_READ | 200 | 读取到已失效的缓存数据（非错误响应，但业务逻辑异常） |
| GEN_MESSAGE_REDELIVERY_LOST | 500 | 消息中间件重投递后丢失原始上下文（traceID、tenantID） |
| GEN_SCHEMA_VALIDATION_FAILED | 400 | 请求体 JSON Schema 校验失败 |
| GEN_FILE_UPLOAD_CORRUPTED | 400 | 上传文件内容损坏（MD5/SHA256 校验失败） |

- **GEN_CACHE_STALE_READ**（HTTP 200）：读取到已失效的缓存数据（非错误响应，但业务逻辑异常）。常见原因：Cache-Aside 模式下 DB 更新成功但缓存删除失败（Redis DEL 返回 0），且未启用 write-through；或 Caffeine local cache refreshAfterWrite=10m 但上游数据变更延迟达 15m。处理动作：监控 cache_read_stale_ratio{cache='user-profile'} > 0.05；检查 application.log 中 'cache_delete_failed' + 'UPDATE user SET name' 相邻出现记录。

- **GEN_MESSAGE_REDELIVERY_LOST**（HTTP 500）：消息中间件重投递后丢失原始上下文（traceID、tenantID）。常见原因：RocketMQ MessageExt 中 userProperties 被消费端错误清空；或 Spring Cloud Stream binder 配置 spring.cloud.stream.bindings.input.consumer.max-attempts=3 但 retryTemplate 未保留 MDC。处理动作：抓包分析 broker->consumer 的 message body 中 __headers 字段是否含 'X-B3-TraceId'；检查 consumer_app.log 中 'MDC cleared' 日志与 'Received message' 时间差。

- **GEN_SCHEMA_VALIDATION_FAILED**（HTTP 400）：请求体 JSON Schema 校验失败。常见原因：OpenAPI 3.0 schema 定义中 address.postal_code 类型为 string，但客户端传入整数 100001；或 json-schema-validator 库版本升级后 stricter boolean coercion 规则启用。处理动作：查看 api-gateway-access-log 中 'schema_violation' 字段；检查 openapi_spec_version metric 对应服务版本是否匹配文档仓库 tag。

- **GEN_FILE_UPLOAD_CORRUPTED**（HTTP 400）：上传文件内容损坏（MD5/SHA256 校验失败）。常见原因：Nginx client_max_body_size=10m 但大文件分片上传时最后一片截断；或 S3 presigned URL 过期后前端仍继续上传，S3 返回 200 但实际只写入部分字节。处理动作：对比 request_header X-Original-Content-MD5 与 s3_object_metadata.etag；检查 nginx-error.log 中 'client intended to send too large body'。


### 通用 明细（5/5）

| 错误码 | HTTP | 含义 |
|---|---|---|
| GEN_TENANT_CONTEXT_MISSING | 400 | 多租户场景下必需的租户标识未提供或无效 |
| GEN_SYSTEM_CLOCK_SKEW | 401 | 系统时钟偏移过大，影响 JWT 签名时效、分布式锁等 |

- **GEN_TENANT_CONTEXT_MISSING**（HTTP 400）：多租户场景下必需的租户标识未提供或无效。常见原因：Header X-Tenant-ID 为空字符串；或 JWT token 中 tenant_id claim 值为 'default'，但数据库 tenants 表中无该租户或状态为 INACTIVE。处理动作：过滤 access_log 中 'X-Tenant-ID:-' 或 'tenant_id=default'；查询 tenants.status != 'ACTIVE' 的 count。

- **GEN_SYSTEM_CLOCK_SKEW**（HTTP 401）：系统时钟偏移过大，影响 JWT 签名时效、分布式锁等。常见原因：容器内 chrony 服务未启用，宿主机时钟漂移 > 5s；或 Kubernetes Node 未配置 NTP 且云厂商时间同步服务（如 AWS SSM）被禁用。处理动作：执行 chronyc tracking | grep 'System time'；检查 node_exporter:node_timex_offset_seconds{job='kubernetes-nodes'} > 5。


