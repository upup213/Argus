> 说明：部分早期故障复盘沿用当时的旧命名（如 `order-svc`、`pay-gateway-03`），
> 与当前《服务清单》中的 `order-service`、`gateway-service` 为同一服务，
> 命名演进过程见《服务清单与版本》的版本管理约定。复盘中的 IP 为当时的 Pod 地址，
> 与《服务器资产清单》中的宿主机 IP 不是同一层级。

## 支付超时（支付宝回调 504）  
**故障时间与持续时长**：2024-03-12 14:22 ~ 15:07（45 分钟）  
**影响范围**：订单中心 /pay/callback 接口超时率从 0.2% 升至 92%，影响当日支付完成订单 17,382 笔（占全天 38%），主要波及华东区用户（占比 64%）  
**发现方式**：Prometheus 告警 `http_request_duration_seconds_bucket{le="1.0", handler="/pay/callback"} > 0.8` 首响（14:22:13）  
**时间线**：  
- 14:22:13 — 支付网关告警触发，SRE 值班响应  
- 14:24:05 — 登录 pay-gateway-03（K8s Pod IP: 10.20.4.117），`curl -v http://order-svc:8080/v1/order/confirm?order_id=O2024031214220001` 超时（>15s）  
- 14:27:33 — 发现 order-svc 所有实例 CPU 持续 >95%，`kubectl top pods -n order | grep order-svc` 显示平均 CPU 使用率 1280m（单核上限 1000m）  
- 14:31:10 — `kubectl exec -it order-svc-7f9b5c4d8-2xq9p -- pstack 1 | grep -A5 "PaymentConfirmService.confirm"` 发现大量线程卡在 `RedisTemplate.opsForValue().get()`，但 Redis 延迟正常（`redis-cli -h redis-prod -p 6379 --latency` 平均 0.3ms）  
- 14:35:42 — 定位到代码中未设置 `RedisTemplate` 的 `setConnectionFactory` 的 `timeout`，实际使用默认 `2000ms`，而上游支付宝回调 SLA 为 1000ms；同时 `@Transactional` 传播行为为 `REQUIRED`，导致 Redis 阻塞时事务锁住 DB 连接池  
- 14:42:00 — 紧急发布 hotfix v2.3.1-rc1，将 `RedisTemplate` 超时设为 `800ms`，并拆分 `confirm()` 方法为非事务性 Redis 查询 + 后置异步 DB 更新  
- 15:07:22 — 超时率回落至 0.15%，告警恢复  

**根因分析**：支付确认流程中 Redis 同步调用未设合理超时（默认 2000ms），叠加事务边界过宽，在 Redis 响应毛刺（P99 从 5ms 升至 1200ms，源于同机房另一业务批量刷缓存）时引发级联阻塞，DB 连接池耗尽（`SHOW STATUS LIKE 'Threads_connected'` 达 298/300）  

**处置过程**：临时扩容 order-svc 实例数（`kubectl scale deploy/order-svc --replicas=12`），手动 kill 长连接（`mysql -u root -p -e "SELECT ID FROM information_schema.PROCESSLIST WHERE TIME > 60;" | xargs -I{} mysql -u root -p -e "KILL {}"`），回滚至 v2.2.7（无效，问题在 v2.2.7 已存在）后紧急上线 hotfix  

**改进项**：  
- 【开发】支付组李伟：3 月 25 日前完成所有 `RedisTemplate` 实例的 `setCommandTimeout(800)` 全局强制注入（Spring Boot `@PostConstruct` 拦截器）  
- 【SRE】张磊：3 月 20 日前在 Prometheus 中新增 `redis_template_timeout_configured{app=~"pay.*|order.*"}` 采集项（通过 Micrometer 自定义 MeterBinder）  
- 【架构】王敏：4 月 10 日前输出《跨服务同步调用超时配置基线》，明确 Redis/HTTP/DB 三级超时必须满足 `T_db < T_redis < T_http < SLA * 0.7`  

**遗留问题**：订单中心 MySQL 主库 `Threads_connected` 预警阈值仍为 280（当前最大负载 298），DBA 组反馈需升级 RDS 规格（待评估成本），**待跟进**  

---  

## Redis 内存打满（cache-prod-01 OOM）  
**故障时间与持续时长**：2024-04-05 02:11 ~ 03:44（93 分钟）  
**影响范围**：用户中心、商品详情页、购物车服务缓存命中率从 92% 降至 11%，接口 P95 延迟从 120ms 升至 2.1s，影响 UV 241 万（凌晨低峰仍达日常 35%）  
**发现方式**：Zabbix 告警 `redis_memory_used_bytes{host="cache-prod-01"} > 28GB`（阈值设为 28GB，总内存 32GB）  
**时间线**：  
- 02:11:08 — Zabbix 告警（cache-prod-01 内存使用 28.4GB）  
- 02:12:33 — `redis-cli -h cache-prod-01 -p 6379 INFO memory | grep -E "(used_memory|maxmemory|mem_fragmentation_ratio)"`：`used_memory:29876543210`（29.8GB），`maxmemory:0`（未启用 maxmemory）  
- 02:15:17 — `redis-cli -h cache-prod-01 -p 6379 CONFIG GET maxmemory` 返回 `maxmemory 0`，确认未启用 LRU 驱逐  
- 02:18:42 — `redis-cli -h cache-prod-01 -p 6379 --bigkeys` 输出：`[00.00%] Sampled 123456 keys, 98765 of them are big... Biggest hash found so far: user:profile:123456789 (1254321 bytes)`  
- 02:22:10 — `redis-cli -h cache-prod-01 -p 6379 MEMORY USAGE user:profile:123456789` 返回 `1254321`，该 key 存储了用户全量历史订单 JSON（含图片 base64），平均大小 1.2MB/人  
- 02:25:55 — 查 `user:profile:*` key 数量：`redis-cli -h cache-prod-01 -p 6379 KEYS "user:profile:*" | wc -l` = 892,431（占全部 key 数 73%）  
- 02:31:20 — 临时执行 `redis-cli -h cache-prod-01 -p 6379 CONFIG SET maxmemory 28gb`，但 OOM Killer 已于 02:29:11 杀死 redis-server 进程  
- 03:05:00 — 重启 Redis 并加载 RDB（耗时 22 分钟），期间所有缓存失效  
- 03:44:18 — 缓存命中率回升至 85%  

**根因分析**：Redis 未配置 `maxmemory`，且用户中心缓存策略缺陷——将整份用户档案（含冗余字段、base64 图片）全量写入单个 hash key，key 平均体积 1.2MB，总量超 1TB 内存需求；`user:profile:*` 占用内存 26.3GB（`redis-cli --scan --pattern "user:profile:*" | xargs -L 1000 redis-cli --eval /tmp/memcalc.lua` 计算得出）  

**处置过程**：紧急启停 cache-prod-01（避免再次 OOM），切流至 cache-prod-02（其 `maxmemory` 已设为 24GB），人工清理 `user:profile:*` 中创建时间 >90 天的 key（`redis-cli -h cache-prod-02 -p 6379 EVAL "for i=1,1000 do redis.call('DEL', unpack(redis.call('KEYS', ARGV[1]..'\\*'))) end" 0 "user:profile:"` 循环执行）  

**改进项**：  
- 【开发】用户中心陈明：4 月 20 日前完成 `user:profile` 缓存重构，拆分为 `user:profile:basic`（<5KB）、`user:profile:orders:recent`（分页，每页 20 条）、`user:profile:images`（CDN 地址，非 base64）  
- 【SRE】张磊：4 月 15 日前在 Redis Operator 中增加 `maxmemory` 强制校验 CRD 字段，禁止 `maxmemory=0` 的 Pod 创建  
- 【DBA】赵芳：4 月 30 日前对所有 Redis 实例执行 `CONFIG REWRITE` 并审计 `maxmemory_policy`（当前 cache-prod-02 为 `noeviction`，需改为 `allkeys-lru`）  

**遗留问题**：cache-prod-02 的 `maxmemory_policy` 仍未修改，当前 `INFO stats | grep evicted_keys` 为 0，但若突增流量可能直接失败而非驱逐，**TODO**  

---  

## 磁盘 inode 耗尽（log-collector-04）  
**故障时间与持续时长**：2024-04-18 09:33 ~ 10:17（44 分钟）  
**影响范围**：日志采集服务停止写入，导致订单、支付、风控等 12 个微服务的 `access.log` 停止上报（ELK pipeline 断流），影响实时监控大盘（如「每分钟支付失败数」指标冻结）  
**发现方式**：Zabbix 告警 `vfs.fs.inode.pfree[{"dev":"/var/log"}] < 5%`  
**时间线**：  
- 09:33:22 — Zabbix 告警（`/var/log` inode 使用率 99.7%）  
- 09:34:15 — `df -i /var/log`：`IUse% = 99%`，`Inodes: 10485760`，`IUsed: 10380921`  
- 09:35:40 — `find /var/log -xdev -type f | cut -d "/" -f 5 | sort | uniq -c | sort -nr | head -10` 发现 `/var/log/app/payment-gateway/` 下有 3,217,482 个文件（均为按秒切割的 `access.log.2024-04-18-09-32-45` 类型）  
- 09:37:02 — `ls -la /var/log/app/payment-gateway/ | head -5` 显示最小文件大小为 `0`（空文件），`stat /var/log/app/payment-gateway/access.log.2024-04-18-09-32-45 | grep "Change:"` 显示 Change 时间为 09:32:45，确认是 logrotate 配置错误导致每秒生成新文件  
- 09:40:11 — 查 `/etc/logrotate.d/payment-gateway`：`create 644 root root` 下误写 `daily` 为 `secondly`（实为 typo，应为 `daily`，但配置被覆盖为 `interval 1s`）  
- 09:42:33 — `rm -f /var/log/app/payment-gateway/access.log.*` 删除全部 321 万个文件（耗时 18 分钟，`rm` 进程 CPU 100%）  
- 09:58:00 — 重启 rsyslog：`systemctl restart rsyslog`  
- 10:17:05 — ELK 新数据流入，Kibana 查看 `index=logstash-*` 最新 @timestamp 为当前时间  

**根因分析**：payment-gateway 日志轮转配置文件中 `interval 1s` 错误替代了 `daily`，且未设 `maxage` 或 `maxsize`，导致每秒新建一个空 log 文件，单目录 inode 在 4 小时内耗尽（平均每秒生成 232 个文件）  

**处置过程**：禁用 logrotate 服务（`systemctl stop logrotate.timer`），手动删除文件后修复配置，`logrotate -d /etc/logrotate.d/payment-gateway` 验证语法，再 `logrotate -f /etc/logrotate.d/payment-gateway` 强制执行一次  

**改进项**：  
- 【运维】刘洋：4 月 25 日前编写 Ansible Playbook，扫描所有 `/etc/logrotate.d/*` 中非法 `interval` 值（仅允许 `daily/weekly/monthly`），自动修复并告警  
- 【SRE】张磊：5 月 5 日前在 Prometheus 中新增 `node_filesystem_files_free{mountpoint="/var/log"}` 监控，并关联告警抑制规则（当 `inode_free < 5%` 时，抑制所有 `/var/log` 下服务的磁盘空间告警）  
- 【开发】支付组李伟：4 月 30 日前将 payment-gateway 日志框架从 Logback 切换为 Log4j2，并启用 `DefaultRolloverStrategy` 的 `max` 参数（`<DefaultRolloverStrategy max="30"/>`）  

**遗留问题**：`/var/log` 分区仍为 ext4 默认 128-byte inode，未调整 `bytes-per-inode`（当前 16384），扩容需重格式化，**待跟进**  

---  

## 发布导致服务不可用（search-api v3.1.0）  
**故障时间与持续时长**：2024-05-07 16:08 ~ 16:52（44 分钟）  
**影响范围**：搜索服务 HTTP 503 率 100%，影响 App 端搜索请求 412,000 次（占当日峰值 87%），H5 搜索降级至兜底词库  
**发现方式**：K8s Event 告警 `Warning FailedMount`（search-api-5c7b9d8f4-xzq2p）  
**时间线**：  
- 16:08:11 — 发布平台触发 search-api v3.1.0 部署（镜像 sha256:ab3c...）  
- 16:08:44 — K8s 事件：`FailedMount: MountVolume.SetUp failed for volume "configmap-search-config" : configmap references non-existent configmap search-config`  
- 16:09:02 — `kubectl get cm -n search` 确认 `search-config` ConfigMap 不存在（原名 `search-cfg`，v3.1.0 的 deployment.yaml 中硬编码引用 `search-config`）  
- 16:10:33 — `kubectl get deploy/search-api -o yaml | grep -A5 "configMapRef"` 确认挂载路径 `/app/conf` 指向 `name: search-config`  
- 16:12:18 — 人工创建空 ConfigMap：`kubectl create cm search-config -n search --from-literal=ES_HOST=es-prod.internal`  
- 16:13:55 — Pod 启动失败：`Readiness probe failed: HTTP probe failed with statuscode: 500`  
- 16:15:22 — `kubectl logs search-api-5c7b9d8f4-xzq2p -n search | tail -20` 显示 `Caused by: java.lang.IllegalArgumentException: ES_PORT must be integer, got 'null'`  
- 16:17:40 — 查 v3.1.0 的 `application-prod.yml`，发现 `es.port: ${ES_PORT:9200}`，但 ConfigMap 中未定义 `ES_PORT` 字段  
- 16:22:00 — 补充 ConfigMap：`kubectl patch cm search-config -n search -p '{"data":{"ES_PORT":"9200"}}'`  
- 16:25:11
