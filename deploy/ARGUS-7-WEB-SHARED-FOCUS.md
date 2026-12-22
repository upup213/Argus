# Argus 第七阶段 Web 跨实例追问

在 Redis 会话模式下，普通聊天和 SSE 共享已确认的部署。应用 A 查到唯一部署后，同一用户和同一会话可以从应用 B 继续追问。每次读取现场时，应用仍重新校验本次凭据、环境调查权限、部署状态和 Prometheus 绑定。

## 配置

- 两个应用实例均启用 `ARGUS_CHAT_MODEL_INTENT=true`，并配置 `DASHSCOPE_API_KEY`。会话后端使用 `session.store=redis`，`REDIS_HOST`、`REDIS_PORT` 和 Redis 库配置指向同一会话库，资产及授权配置保持一致。模型意图默认关闭。本批修正包内配置和示例中的 `spring.data.redis` 层级，使 Docker 的 `REDIS_HOST` 和 `REDIS_PORT` 生效。
- Redis 使用独立的 `argus:web-focus:v1:` 键前缀。键由已认证用户和会话 ID 派生，确认记录包含版本标记、环境、服务 ID 和部署 ID，30 分钟到期。读取追问不会延长有效期。Redis 模式下无法读取目标时，应用不会退回本地目标。`session.store=memory` 仍可用于单实例。若部署使用 Redis ACL，应用账户需要能读取和更新该前缀，并允许该前缀的原子比较更新脚本。
- 清空当前用户的会话、查到多个部署或部署停用都会使旧目标无法继续用于追问。清空写入无目标的版本标记，阻止已经开始分类的请求重新保存该目标。若共享状态写入失败，清空请求会返回失败。

现有聊天历史的 Redis 键不变。本地缓存里的旧目标不会迁移，升级后需要确认一次部署。

## 隔离复验

通过环境变量提供测试 `DASHSCOPE_API_KEY`。压测机预装 `redis:7-alpine`、`postgres:16-alpine`、`prom/prometheus:v3.5.0`、`eclipse-temurin:17-jre` 和 `python:3.12-alpine` 后，运行以下命令。

```bash
python3 -B deploy/verify_web_intent.py <candidate.jar> --shared-focus
python3 -B deploy/verify_web_intent.py <candidate.jar> --semantic
python3 -B deploy/verify_web_intent.py <candidate.jar>
```

第一条验证两实例、共享 Redis、真实百炼和真实 Prometheus。其余命令验证单实例内存模式和默认关闭时的原路径。隔离环境不发布容器端口，启动和清理只涉及本次测试资源。证据使用 `argus.observability.request-evidence=true` 和单行 `logging.pattern.level=%5p`。现场查询仍仅覆盖 Prometheus 抓取状态。
