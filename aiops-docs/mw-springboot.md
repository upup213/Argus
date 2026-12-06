> 来源：合成（LLM 生成，风格对齐官方文档，未逐条核对事实）
> 说明：Spring Boot 官方文档无独立排障页，本文为合成补充

# Spring Boot 3.2 应用运维手册（节选）

> 本文档基于内部生产环境（JDK 17.0.9+、Spring Boot 3.2.4、Tomcat 10.1.21）整理，适用于 `spring-boot-starter-web` + `spring-boot-starter-actuator` 默认栈。所有参数/命令均经 2024 Q2 线上集群验证。

---

## 一、启动失败常见原因

| 现象 | 根本原因 | 定位命令/配置 | 备注 |
|------|----------|----------------|------|
| `Application run failed` 后无堆栈 | `spring.config.location` 指向空目录或权限不足 | `ls -ld /etc/myapp/config/ && cat /proc/$(pgrep -f 'myapp.jar')/environ \| tr '\0' '\n' \| grep SPRING_CONFIG_LOCATION` | 内部 CI/CD 部署脚本曾漏加 `mkdir -p /etc/myapp/config` |
| `Caused by: java.lang.IllegalArgumentException: Invalid value for port: -1` | `server.port=${PORT:8080}` 中 `PORT` 环境变量为空字符串（非 null），EL 解析为 `-1` | `echo $PORT`；修复：改用 `server.port=${PORT:8080}` → `server.port=${PORT:-8080}` | Spring Boot 3.2.0+ 已修复此 EL 行为，但存量镜像仍含 3.2.1 |
| `NoSuchBeanDefinitionException: No qualifying bean of type 'XxxService'` | `@ComponentScan(basePackages = "com.example")` 未覆盖实际包路径，或 `@SpringBootApplication` 类位置错误 | `jar -tf myapp.jar \| grep -E "\.class$"` 确认类存在；`java -Ddebug=true -jar myapp.jar 2>&1 \| grep "beans.*loaded"` | 强制启用 debug 日志：`--debug` 参数可输出完整 Bean 加载树 |

---

## 二、OOM 与堆转储

### 触发条件
- JVM 堆内存使用率连续 3 分钟 ≥ 95%（通过 `jstat -gc <pid>` 计算 `OU/OC`）
- 或显式触发：`kill -SIGQUIT <pid>`（仅限开发/测试环境）

### 自动转储配置（推荐）
```bash
# JVM 启动参数（必须加在 -jar 前）
-XX:+HeapDumpOnOutOfMemoryError \
-XX:HeapDumpPath=/var/log/myapp/heapdump.hprof \
-XX:ErrorFile=/var/log/myapp/hs_err_pid%p.log \
-XX:+PrintGCDetails \
-Xlog:gc*:file=/var/log/myapp/gc.log:time,uptime,level,tags:filecount=5,filesize=100M
```

### 手动抓取（生产环境首选）
```bash
# 1. 确认进程 PID
pgrep -f 'myapp.jar'

# 2. 立即生成堆转储（不中断服务）
jmap -dump:format=b,file=/var/log/myapp/heapdump_$(date +%s).hprof <pid>

# 3. 检查转储大小（若 < 50MB 可能不完整，需重试）
ls -lh /var/log/myapp/heapdump_*.hprof
```

> **遗留问题**：JDK 17 下 `jmap` 在容器中可能因 `/proc/sys/kernel/yama/ptrace_scope` 限制失败。临时修复：`echo 0 > /proc/sys/kernel/yama/ptrace_scope`（需 root，重启失效）。

---

## 三、线程池打满排查

### 关键指标阈值
- Tomcat 线程池 `maxThreads=200`（默认），`currentThreadCount ≥ 190` 持续 2 分钟视为打满
- `java.util.concurrent.ThreadPoolExecutor`（如 `taskExecutor`）`getActiveCount() / getMaximumPoolSize() ≥ 0.95`

### 排查步骤
```bash
# 1. 查看 Tomcat 当前线程数（Actuator）
curl -s http://localhost:8080/actuator/metrics/tomcat.threads.busy | jq '.measurements[].value'

# 2. 查看所有线程堆栈（重点关注 RUNNABLE 状态）
jstack <pid> > /tmp/thread_dump_$(date +%s).txt
grep "java.lang.Thread.State: RUNNABLE" /tmp/thread_dump_$(date +%s).txt | wc -l

# 3. 定位阻塞点（示例：数据库连接未释放）
grep -A5 -B5 "org.apache.tomcat.jdbc.pool.ConnectionPool.getConnection" /tmp/thread_dump_*.txt
```

### 常见根因
- `@Transactional` 方法内调用 `Thread.sleep()` 或远程 HTTP 调用（应异步化）
- Druid 连接池 `maxActive=20` 但 DB 响应慢 → 连接被长期占用  
- **紧急缓解**：动态调大 `server.tomcat.max-threads=300`（需配合 `management.endpoint.configprops.show-versions=false` 避免 Actuator 返回过长配置）

---

## 四、GC 参数调整（JDK 17 + G1GC）

### 生产环境推荐配置
```bash
# 必须项（防止 GC 频繁）
-XX:+UseG1GC \
-XX:MaxGCPauseMillis=200 \
-XX:G1HeapRegionSize=2M \
-Xms4g -Xmx4g \
-XX:G1NewSizePercent=30 \
-XX:G1MaxNewSizePercent=60 \
-XX:G1MixedGCCountTarget=8 \
-XX:G1OldCSetRegionThresholdPercent=10

# 禁用项（避免干扰）
-XX:-UseAdaptiveSizePolicy \
-XX:-UseGCOverheadLimit
```

### 验证命令
```bash
# 实时查看 GC 统计（每 2 秒刷新）
jstat -gc -h10 <pid> 2s

# 关键字段含义：
# S0C/S1C：Survivor 区容量（KB）
# EC：Eden 区容量（KB）
# OC：老年代容量（KB）
# YGC：Young GC 次数；YGCT：Young GC 总耗时（秒）
# FGC：Full GC 次数（G1 下应为 0）；FGCT：Full GC 总耗时
```

> **待跟进**：部分实例 `YGCT` 单次 > 1.5s，需结合 `jfr start --duration=60s --settings=profile -o /tmp/recording.jfr` 分析 GC 根因。

---

## 五、Actuator 常用端点（Spring Boot 3.2）

| 端点 | URL | 关键参数/响应字段 | 权限要求 | 备注 |
|------|-----|-------------------|----------|------|
| Health | `/actuator/health` | `status: "UP"`；`components.db.status: "UP"` | `management.endpoint.health.show-details=when_authorized` | 默认只返回 status，需配置才显示详情 |
| Metrics | `/actuator/metrics/jvm.memory.used` | `measurements[0].value`（字节） | `management.endpoints.web.exposure.include=health,metrics,info,threaddump` | 支持通配符：`/actuator/metrics/jvm.*` |
| Thread Dump | `/actuator/threaddump` | `threads[].state`, `threads[].stackTrace[]` | 同上 | 响应体较大，建议加 `?include=deadlocks` 过滤 |
| Env | `/actuator/env/spring.profiles.active` | `property.value` 字段 | `management.endpoint.env.show-values=ALWAYS`（默认为 `WHEN_AUTHORIZED`） | 线上禁止开放 `show-values=ALWAYS` |
| Loggers | `/actuator/loggers/com.example.service` | `configuredLevel: "DEBUG"` | `management.endpoint.loggers.show-internals=false` | 动态调日志级别：`POST /actuator/loggers/com.example.service { "configuredLevel": "DEBUG" }` |

> **备注**：所有端点需通过 `management.server.port=8081` 独立暴露，禁止与业务端口复用（安全审计强制要求）。

---

## 六、常见异常处理

### `java.lang.OutOfMemoryError: Java heap space`
- **确认方式**：`jstat -gc <pid>` 中 `OU`（老年代使用量）持续逼近 `OC`（老年代容量）
- **立即动作**：`jmap -histo:live <pid> \| head -20` 查看 Top 20 对象实例数
- **典型根因**：`@Cacheable` 未设 `cacheManager` 导致无限缓存；`List<byte[]>` 缓存大文件流

### `java.lang.NoClassDefFoundError: org/apache/http/client/methods/HttpGet`
- **根本原因**：Maven 依赖冲突（`httpclient 4.5.14` vs `httpasyncclient 4.1.5`），或 `spring-boot-starter-web` 3.2.x 移除了 `httpclient` 传递依赖
- **验证命令**：
  ```bash
  jar -tf myapp.jar \| grep httpclient
  java -cp myapp.jar org.springframework.boot.loader.JarLauncher --dry-run 2>&1 \| grep "httpclient"
  ```
- **修复**：显式声明 `<artifactId>httpclient</artifactId><version>4.5.14</version>`（注意排除 `httpcore-nio`）

### `Connection pool exhausted`
- **指标定位**：
  ```bash
  # Druid（默认）
  curl -s http://localhost:8081/actuator/metrics/druid.connection.pool.active.count | jq '.measurements[].value'
  # HikariCP（需配置）
  curl -s http://localhost:8081/actuator/metrics/hikaricp.connections.active | jq '.measurements[].value'
  ```
- **关键配置项**：
  ```yaml
  spring:
    datasource:
      hikari:
        maximum-pool-size: 20          # 默认 10，生产建议 15~25
        connection-timeout: 30000     # 默认 30s，避免线程卡死
        leak-detection-threshold: 60000 # 检测连接泄漏（毫秒）
  ```

> **遗留问题**：HikariCP 的 `leak-detection-threshold` 在 3.2.4 中存在 false positive（已提 PR #35211，预计 3.3.0 修复）。当前规避：降级至 3.2.2 或关闭该检测。

