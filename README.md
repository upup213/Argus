# Argus

[目标蓝图](ARGUS-BLUEPRINT.md) · [当前现状](ARGUS-STATUS.md) · [八阶段计划与验收清单](ARGUS-PLAN.md)

> 基于 Spring Boot + Spring AI 的智能问答与 AIOps 智能运维系统

[![Java](https://img.shields.io/badge/Java-17-orange)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.12-brightgreen)](https://spring.io/projects/spring-boot)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Argus 是一个面向服务器运维场景的 AI 智能体系统，围绕两条能力线构建：

- **RAG 智能问答**：Milvus 向量检索 + BM25 关键词召回 + RRF 融合 + gte-rerank 重排，配合 DashScope 通义千问，提供检索增强生成、多轮对话与 SSE 流式输出。
- **AIOps 智能运维**支持手动分析和 Alertmanager 自动告警。Supervisor 调度调查，结合内部手册、Prometheus 指标、Loki 日志和可选数据库快照生成报告。

> 已实现能力和规划中能力严格区分，见下方“项目状态”。

## 项目状态

| 能力 | 状态 |
|---|---|
| 对话、RAG、SSE、会话、鉴权、可观测性 | 已实现 |
| 混合检索（BM25 + RRF）与 gte-rerank 重排 | 已实现，可用 `RAG_RETRIEVAL_MODE` 切换 |
| AIOps 手动分析（`POST /api/ai_ops`） | 已实现，用户触发 |
| Alertmanager Webhook、事件指纹幂等和 PostgreSQL 事件记录 | 初版代码已加入，需启用 `ALERTING_ENABLED` 和 PostgreSQL |
| 告警自动分析 Worker、报告持久化与重试 | 初版代码已加入，需额外启用 `ALERT_ANALYSIS_ENABLED` |
| 实例取证、飞书通知与人工复盘 | 已有演练记录，跨入口的服务定位与权限控制待完善 |

---

## 目录

- [核心特性](#核心特性)
- [系统架构](#系统架构)
- [核心链路](#核心链路)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [快速开始](#快速开始)
- [API 接口](#api-接口)
- [配置说明](#配置说明)
- [评测结果](#评测结果)
- [测试与 CI](#测试与-ci)
- [安全设计](#安全设计)
- [路线图](#路线图)
- [已知限制](#已知限制)
- [许可证](#许可证)

---

## 核心特性

- **RAG 问答**：标题/段落分片 + 向量检索 + BM25 关键词召回 + RRF 融合 + gte-rerank 重排 + 多轮上下文 + SSE 流式输出。
- **告警处理**通过 PostgreSQL 保存事件与调查轨迹，支持异步分析、飞书通知和复盘反馈。
- **Agent 工具集**：文档检索、告警查询、日志查询、时间工具，可自动触发调用。
- **会话治理**：Redis / 内存双后端、LRU 淘汰、TTL 过期清理、上下文窗口维护。
- **工程化加固**：统一响应体、全局异常处理、TraceId 链路、X-API-Key 鉴权、CORS 白名单、启动配置校验。
- **性能与稳定性**：Embedding 结果缓存、批量向量化与批量写入、有界 SSE 线程池、Resilience4j 限流/超时/重试。
- **可观测性**：Spring Boot Actuator + Micrometer + Prometheus 指标暴露。
- **异步索引**：文件上传与目录重建均通过异步任务执行，返回 `taskId` 可查询进度。
- **Web 界面**：内置测试界面（Markdown 渲染 + 代码高亮），开箱可用。

---

## 系统架构

```mermaid
flowchart LR
    subgraph Client["客户端"]
        WEB["Web 界面"]
        API["REST / SSE 调用方"]
    end

    AUTH["X-API-Key 鉴权过滤器\nCORS 白名单"]

    subgraph Controllers["接口层"]
        CHAT["ChatController\n/chat /chat_stream /ai_ops"]
        UP["FileUploadController\n/upload"]
        IDX["IndexTaskController\n/index/tasks"]
        MHC["MilvusCheckController\n/milvus/health"]
    end

    subgraph Services["服务层"]
        CS["ChatService\nReactAgent"]
        AIS["AiOpsService\nPlanner-Executor-Replanner"]
        RAG["RagService / Vector*"]
        IDXSVR["VectorIndexService\nIndexTaskManager"]
    end

    subgraph Tools["Agent 工具集"]
        DOCS["InternalDocsTools"]
        MET["QueryMetricsTools"]
        LOGS["QueryLogsTools"]
        TIME["DateTimeTools"]
    end

    subgraph Storage["存储 / 外部依赖"]
        MILVUS[("Milvus\n向量库")]
        REDIS[("Redis\n会话 / Embedding 缓存")]
        PROM["Prometheus"]
        CLS["腾讯云 CLS\n(MCP / SSE)"]
        DASH["DashScope\nqwen3-max / embedding"]
    end

    WEB --> AUTH
    API --> AUTH
    AUTH --> Controllers
    CHAT --> CS --> Tools
    CHAT --> AIS --> Tools
    UP --> IDXSVR
    IDX --> IDXSVR
    RAG --> MILVUS
    DOCS --> MILVUS
    MET --> PROM
    LOGS --> CLS
    CS --> DASH
    AIS --> DASH
    IDXSVR --> MILVUS
    IDXSVR --> REDIS
```

---

## 核心链路

### 1. 用户请求时序（已实现）

```mermaid
sequenceDiagram
    autonumber
    participant U as 用户 / 浏览器
    participant C as ChatController
    participant S as ChatService
    participant A as ReactAgent
    participant T as Agent 工具
    participant D as Milvus / Prometheus / CLS
    participant R as Redis

    U->>C: POST /api/chat_stream
    C->>R: 读取会话历史
    R-->>C: 最近 6 轮消息
    C->>S: 组装 system prompt + 历史
    S->>A: agent.stream(question)
    A->>T: 按需调用 @Tool
    T->>D: 向量检索 / 告警查询 / 日志检索
    D-->>T: 结果
    T-->>A: 结构化 JSON
    A-->>C: StreamingOutput(token)
    C-->>U: SSE message(content)
    A-->>C: 生成完成
    C->>R: 写入本轮问答
    C-->>U: SSE message(done)
```

### 2. 用户端到端流程（已实现）

```mermaid
flowchart TD
    U["用户提问"] --> G{"问题类型"}
    G -->|"知识 / 操作问答"| R["ReactAgent"]
    G -->|"告警分析"| O["AIOps 编排"]
    R --> RT["工具调用"]
    RT --> V[("Milvus 知识库")]
    RT --> P["Prometheus 告警"]
    RT --> L["CLS 日志 / MCP"]
    O --> PL["Planner 拆解"]
    PL --> EX["Executor 执行"]
    EX --> RT
    EX --> RP["Replanner 再规划"]
    RP -->|"FINISH"| REP["固定模板报告"]
    R --> ANS["SSE 流式回答"]
    REP --> ANS
    ANS --> U
```

### 3. 自动告警处理时序

> 启用后台 Worker 后可自动生成报告。飞书通知需[单独配置](deploy/alerting/feishu.md)。

```mermaid
sequenceDiagram
    autonumber
    participant P as Prometheus
    participant AM as Alertmanager
    participant API as 接收接口 /api/alerts
    participant DB as PostgreSQL 事件库
    participant Q as 队列 / Worker
    participant AI as AIOps
    participant D as 飞书通知队列

    P->>AM: 规则 firing
    AM->>API: POST webhook (alerts[])
    API->>DB: 指纹 + startsAt 幂等写入
    DB-->>API: 新事件 / 重复事件
    API-->>AM: 202 Accepted
    Note over API,Q: 自动分析由 ALERT_ANALYSIS_ENABLED 控制
    Q->>AI: 取任务 + 告警上下文
    AI-->>Q: 报告 / PARTIAL
    Q->>DB: 报告 + 事件处理结果
    Q->>D: 入队通知（启用时）
    AM->>API: resolved
    API->>DB: 更新事件状态为 resolved
```

---

## 技术栈

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 17 | 开发语言 |
| Spring Boot | 3.2.12 | 应用框架 |
| Spring AI / Spring AI Alibaba | 1.1.0 / 1.1.0.0-RC2 | AI Agent 与 DashScope 集成 |
| DashScope SDK | 2.17.0 | 通义千问对话 + 文本向量化（`text-embedding-v4`）|
| Milvus | 2.5.10（SDK 2.6.10）| 向量数据库 |
| Redis | 7 | 会话存储 + Embedding 缓存 |
| Resilience4j | 2.2.0 | 限流 / 超时 / 重试 |
| Micrometer + Prometheus | - | 可观测性指标 |
| Spring AI MCP Client (WebFlux) | - | 接入腾讯云 CLS 日志服务 |
| Maven / JaCoCo | - | 构建与测试覆盖率门禁 |

---

## 项目结构

```
Argus/
├── src/main/java/org/example/
│   ├── controller/                 # 接口层
│   │   ├── ChatController.java         # 对话 / 流式 / AIOps / 会话
│   │   ├── FileUploadController.java   # 文件上传（异步索引）
│   │   ├── IndexTaskController.java    # 索引任务管理
│   │   └── MilvusCheckController.java  # Milvus 健康检查
│   ├── service/                    # 服务层
│   │   ├── ChatService.java            # ReactAgent 对话编排
│   │   ├── AiOpsService.java           # AIOps 多 Agent 编排
│   │   ├── RagService.java             # RAG 检索增强
│   │   └── Vector*.java                # 向量化 / 索引 / 检索 / 迁移
│   ├── agent/tool/                 # Agent 工具集
│   │   ├── DateTimeTools.java          # 时间工具
│   │   ├── InternalDocsTools.java      # 文档检索
│   │   ├── QueryMetricsTools.java      # 告警查询（Prometheus）
│   │   └── QueryLogsTools.java         # 日志查询（CLS / MCP）
│   ├── common/                     # 通用组件
│   │   ├── session/                    # SessionStore（Redis / 内存 / 降级）
│   │   ├── cache/                      # EmbeddingCache
│   │   ├── ApiResponse / ErrorCode / BizException / GlobalExceptionHandler
│   │   └── TraceIdFilter               # 链路追踪
│   ├── config/                     # 配置（鉴权、CORS、Milvus、DashScope、线程池…）
│   ├── repository/                 # VectorRepository
│   ├── task/                       # IndexTaskManager（异步索引）
│   └── util/                       # FilenameSanitizer 等
├── src/main/resources/
│   ├── static/                     # Web 测试界面
│   ├── application.yml             # 运行配置（敏感值走环境变量）
│   └── application.yml.example     # 配置模板（含环境变量清单）
├── src/test/java/                  # Mockito 离线单元测试
├── deploy/runbooks/                # 内部排查手册
├── eval/                           # 检索评测脚本、评测集与报告
├── scripts/ci.sh                   # CI 门禁脚本
├── Dockerfile                      # 多阶段构建，非 root 运行
├── docker-compose.yml              # 全栈编排（app+redis+milvus+etcd+minio+attu）
├── vector-database.yml             # 仅向量库编排（本地开发用）
└── Makefile                        # 初始化 / 启停 / 上传 / CI 命令
```

---

## 快速开始

### 环境要求

- **JDK 17**、**Maven 3.8+**
- **Docker + Docker Compose**（运行 Milvus / Redis）
- 阿里云 **DashScope API Key**（[获取地址](https://bailian.console.aliyun.com/)）
- （可选）腾讯云 CLS MCP 端点，用于真实日志查询

### 环境变量

应用启动前需注入以下环境变量。**标记为“必填”的变量缺失时应用会启动失败（fail-fast）**，敏感值一律通过环境变量注入，切勿写入配置文件。

| 环境变量 | 必填 | 默认值 | 说明 |
|----------|------|--------|------|
| `DASHSCOPE_API_KEY` | 是 | - | DashScope LLM + Embedding 共用密钥 |
| `APP_API_KEY` | 是 | - | 对外 API Key（`X-API-Key` 请求头）|
| `MILVUS_URI` | 是 | 空 | Milvus 连接地址（如 `http://localhost:19530`）|
| `MILVUS_TOKEN` | 否 | 空 | Milvus 访问令牌 |
| `MILVUS_DATABASE` | 否 | `default` | Milvus 数据库 |
| `MCP_TENCENT_CLS_SSE_ENDPOINT` | 使用 CLS MCP 时填写 | - | 腾讯云 CLS MCP SSE 端点（路径含凭证）|
| `SPRING_AI_MCP_CLIENT_ENABLED` | 否 | `true` | 设为 `false` 关闭 MCP，离线 / Mock 时使用 |
| `REDIS_HOST` / `REDIS_PORT` | 否 | `localhost` / `6379` | Redis 地址 |
| `REDIS_PASSWORD` | 否 | 空 | Redis 密码 |
| `APP_ALLOWED_ORIGINS` | 否 | 空 | CORS 白名单，逗号分隔；空 = 拒绝跨域 |
| `RAG_RETRIEVAL_MODE` | 否 | `vector` | `vector` / `bm25` / `hybrid` / `hybrid+rerank` |
| `RAG_RERANK_ENABLED` | 否 | `true` | 重排开关，失败时降级为 RRF 顺序 |
| `ALERTING_ENABLED` | 否 | `false` | 启用 Alertmanager Webhook 与事件持久化 |
| `ALERT_ANALYSIS_ENABLED` | 否 | `false` | 启用数据库轮询 Worker 自动调用 AIOps，会产生模型调用 |
| `ALERT_WEBHOOK_TOKEN` | 告警启用时必填 | - | Webhook 专用 Bearer token |
| `ALERT_DATABASE_URL` | 否 | 本机 PostgreSQL | 告警事件数据库 JDBC 地址 |
| `ALERT_DATABASE_USERNAME` / `ALERT_DATABASE_PASSWORD` | 告警启用时必填 | `argus` / 空 | PostgreSQL 凭证 |

> 集合名、上传路径、会话后端目前在 `application.yml` 中直接配置（`milvus.collection-name`、`file.upload.path`、`session.store`）。纯离线演示可设 `SPRING_AI_MCP_CLIENT_ENABLED=false`、`CLS_MOCK_ENABLED=true`、`PROMETHEUS_MOCK_ENABLED=true`。完整清单与密钥轮换指引见 [`application.yml.example`](src/main/resources/application.yml.example)。

### 方式一：Docker Compose 全栈部署（推荐）

一键拉起应用 + Redis + Milvus（含 etcd / MinIO / Attu 管理台）：

```bash
# 1. 准备环境变量（也可写入 .env 供 Compose 读取）
export DASHSCOPE_API_KEY=your-dashscope-key
export APP_API_KEY=your-app-api-key
export REDIS_PASSWORD=your-redis-password
export MCP_TENCENT_CLS_SSE_ENDPOINT=your-mcp-endpoint

# 2. 启动全栈
docker compose up -d --build
```

启动后服务暴露于 `http://localhost:9900`，Attu（Milvus Web UI）位于 `http://localhost:8000`。

### 方式二：本地开发

```bash
# 1. 启动 Milvus 向量库（含 Attu 管理台）
docker compose -f vector-database.yml up -d

# 2. 启动 Redis（会话 + Embedding 缓存；本地开发可设 SESSION_STORE=memory 跳过）
docker run -d --name argus-redis -p 6379:6379 redis:7-alpine

# 3. 注入环境变量后启动应用
export DASHSCOPE_API_KEY=your-dashscope-key
export APP_API_KEY=your-app-api-key
export MCP_TENCENT_CLS_SSE_ENDPOINT=your-mcp-endpoint
mvn spring-boot:run
```

### 初始化知识库

将 `deploy/runbooks/` 下的运维文档向量化写入 Milvus（上传后异步索引，可轮询 `taskId` 查看进度）：

```bash
# 上传单个文档并触发向量化
curl -X POST http://localhost:9900/api/upload \
  -H "X-API-Key: $APP_API_KEY" \
  -F "file=@deploy/runbooks/SeckillCpuHigh.md"

# 也可用 Makefile 批量上传 deploy/runbooks/*.md
make upload
# 或一键初始化（启动向量库 → 启动服务 → 上传文档）
make init
```

> 运行时手册来自 `deploy/runbooks/`。旧评测目录 `aiops-docs/` 仅供离线实验。评测向量使用独立集合 `argus_eval`。上传前将 `APP_API_KEY` 导出到环境变量，上传后请核对异步任务与实际召回。参见 [阶段计划](ARGUS-PLAN.md)。

### 验证

```bash
# 健康检查（免鉴权）
curl http://localhost:9900/actuator/health

# Milvus 连通性（需鉴权）
curl -H "X-API-Key: $APP_API_KEY" http://localhost:9900/milvus/health
```

---

## API 接口

### 鉴权

除静态资源与 `/actuator/health`、`/actuator/info` 外，所有接口（`/api/**`、`/milvus/**`）均需携带请求头：

```
X-API-Key: <APP_API_KEY>
```

鉴权失败返回 `HTTP 401`：

```json
{"code": 401, "message": "unauthorized", "data": null}
```

统一响应体格式：

```json
{ "code": 0, "message": "success", "data": { ... } }
```

### 对话

**流式对话（推荐，SSE）**

```bash
POST /api/chat_stream
Content-Type: application/json
X-API-Key: <APP_API_KEY>

{ "Id": "session-123", "Question": "什么是向量数据库？" }
```

SSE 事件以 `message` 命名推送 JSON，`type` 取值：`session` / `content` / `error` / `done`。支持自动工具调用与多轮对话。

**普通对话**

```bash
POST /api/chat
Content-Type: application/json
X-API-Key: <APP_API_KEY>

{ "Id": "session-123", "Question": "什么是向量数据库？" }
```

一次性返回完整结果，支持工具调用与多轮对话。

### AIOps 智能运维

```bash
POST /api/ai_ops
X-API-Key: <APP_API_KEY>
```

用户触发后执行「读取告警 → 拆解任务 → 执行诊断 → 生成报告」的多 Agent 流程；SSE 先推送进度，再分段推送最终报告。

### Alertmanager 事件接收

设置 `ALERTING_ENABLED=true`、PostgreSQL 连接配置和独立的 `ALERT_WEBHOOK_TOKEN` 后，`POST /api/alerts` 可接收 Alertmanager webhook，验证 Bearer token，将 firing / resolved 告警按 fingerprint 与 startsAt 组成事件键写入 PostgreSQL。重复投递会更新事件并增加 `repeat_count`。设置 `ALERT_ANALYSIS_ENABLED=true` 后，数据库轮询 Worker 会领取 firing 事件、调用现有 AIOps 流程并将结构化报告、重试次数和失败状态持久化。自动分析默认关闭以避免未配置阶段产生模型费用。Supervisor 调查路径按实例与时间窗取证，详见[演练记录](deploy/alerting/README.md)。

使用 Docker Compose 时，可先启动可选的事件数据库，再启用应用中的告警配置：

```bash
docker compose --profile alerting up -d alert-db
docker compose up -d --build app
```

需在 `.env` 中设置 `ALERTING_ENABLED=true`、`ALERT_ANALYSIS_ENABLED=true`、`ALERT_WEBHOOK_TOKEN`、`ALERT_DATABASE_PASSWORD`，并重建应用容器。若只想接收并记录事件，可将 `ALERT_ANALYSIS_ENABLED` 保持为 `false`。Alertmanager receiver 示例：

```yaml
route:
  receiver: argus
  group_by: [alertname, service]
receivers:
  - name: argus
    webhook_configs:
      - url: http://argus-app:9900/api/alerts
        send_resolved: true
        http_config:
          authorization:
            type: Bearer
            credentials: <与 ALERT_WEBHOOK_TOKEN 相同的值>
```

Webhook 返回 `202`、本次新增/重复/恢复事件计数和事件 ID。`GET /api/alerts/{eventId}` 使用应用的 `X-API-Key` 查询事件、分析状态与报告。

### 会话管理

| 方法 | 路径 | 说明 |
|------|------|------|
| `POST` | `/api/chat/clear` | 清空会话历史（Body：`{"Id":"session-123"}`）|
| `GET`  | `/api/chat/session/{sessionId}` | 获取会话信息（消息对数、创建时间）|

### 文件与索引

| 方法 | 路径 | 说明 |
|------|------|------|
| `POST` | `/api/upload` | 上传文档（`multipart/form-data`，字段 `file`），自动异步向量化并返回 `taskId` |
| `POST` | `/api/index/tasks` | 触发目录重建（Body 可选：`{"directoryPath":"..."}`）|
| `GET`  | `/api/index/tasks/{taskId}` | 查询索引任务状态 |
| `GET`  | `/api/index/tasks?page=0&size=50` | 分页列出索引任务 |

> 上传仅支持 `.txt` / `.md`（见 `file.upload.allowed-extensions`），文件名经过净化以防御路径穿越。

### 可观测性

| 路径 | 说明 |
|------|------|
| `/actuator/health` | 健康检查（免鉴权，适合探针）|
| `/actuator/info` | 应用信息（免鉴权）|
| `/actuator/metrics` | 指标列表（需鉴权）|
| `/actuator/prometheus` | Prometheus 指标抓取端点（需鉴权）|

---

## 配置说明

核心配置位于 [`application.yml`](src/main/resources/application.yml)，敏感值通过 `${VAR}` 占位符从环境变量读取。常用配置项：

| 配置键 | 默认值 | 说明 |
|--------|--------|------|
| `server.port` | `9900` | 服务端口 |
| `milvus.uri` / `token` / `database` | 环境变量 | Milvus 连接 |
| `milvus.collection-name` | `biz` | 向量集合名 |
| `rag.top-k` | `3` | 最终保留条数 |
| `rag.retrieval.mode` | `vector` | `vector` / `bm25` / `hybrid` / `hybrid+rerank` |
| `rag.retrieval.candidate-k` | `30` | 混合检索每路候选数 |
| `rag.retrieval.rrf-k` | `60` | RRF 平滑常数 |
| `rag.rerank.provider` / `model` | `dashscope` / `gte-rerank-v2` | 重排服务 |
| `rag.rerank.timeout-ms` | `2000` | 重排超时，失败降级为 RRF 顺序 |
| `rag.model` | `qwen3-max` | 对话大模型 |
| `dashscope.embedding.model` | `text-embedding-v4` | 向量化模型 |
| `document.chunk.max-size` / `overlap` | `800` / `100` | 文档分片大小 / 重叠 |
| `session.store` / `max-size` / `ttl` | `redis` / `10000` / `24h` | 会话后端 / 容量 / 存活期 |
| `cache.embedding.ttl` | `7d` | Embedding 缓存有效期 |
| `index.insert.batch-size` | `256` | 批量写入 Milvus 的批大小 |
| `resilience4j.*` | 见配置 | 限流 / 超时 / 重试策略 |
| `management.endpoints.web.exposure.include` | `health,info,metrics,prometheus` | 暴露的 Actuator 端点 |

Mock 开关（用于离线测试）：`prometheus.mock-enabled`、`cls.mock-enabled` 设为 `true` 可返回模拟数据；对应环境变量为 `PROMETHEUS_MOCK_ENABLED`、`CLS_MOCK_ENABLED`。

---

## 评测结果

以下为已移除的旧语料在 v3 开发集（117 题）上的历史结果。当前运行手册需单独评测。

| 方案 | HitRate@5 | Recall@5 | 证据完整率@5 | MRR@10 |
|---|---:|---:|---:|---:|
| 纯向量 | 73.5% | 62.4% | 51.3% | 0.568 |
| 混合检索 + 重排 | 75.2% | 64.5% | 53.8% | 0.604 |

指标定义与逐题结果见 [eval/检索评测最终报告.md](eval/检索评测最终报告.md)。这是开发集结果，不是线上准确率；跨文档多证据集的结论另见该报告。

---

## 测试与 CI

单元测试为 **Mockito 离线测试**，运行时无需注入 `DASHSCOPE_API_KEY`。

```bash
# 运行单元测试
make test          # = mvn -B test

# 运行 CI 门禁（构建 + 测试 + JaCoCo 覆盖率 + 密钥明文检查 + System.out 检查）
make ci            # = bash scripts/ci.sh
```

CI 门禁包含：

1. `mvn clean verify`（含 JaCoCo 覆盖率门禁，`service` 与 `agent.tool` 包指令覆盖率 ≥ 70%）
2. 密钥明文扫描（阻断 `sk-` 类 Key 入库）
3. 业务代码禁用 `System.out.print`

GitHub Actions 复用同一 `scripts/ci.sh`，见 [`.github/workflows/ci.yml`](.github/workflows/ci.yml)。

---

## 安全设计

- **接口鉴权**：`X-API-Key` 过滤器，Key 比较采用恒定时间算法（防时序侧信道），失败返回统一 `401` 错误体。
- **CORS 收紧**：跨域来源白名单（`APP_ALLOWED_ORIGINS`），默认拒绝一切跨域。
- **密钥治理**：所有敏感值经环境变量注入，缺失即启动失败；配置文件仅保留 `${VAR}` 占位符；CI 阻断密钥明文入库。
- **上传防护**：文件名净化 + 白名单正则 + 归一化路径兜底，防御目录穿越；限制上传扩展名与大小。
- **容器最小权限**：Dockerfile 以非 root 用户运行，多阶段构建仅保留运行时产物。

> 取舍说明：当前鉴权为最小可用的 API Key 方案，用于防匿名滥用 / 盗刷 LLM 费用 / 误删数据，不提供用户身份、RBAC 与审计。

## 路线图

下一步是按服务名和环境定位部署实例及观测标签。各阶段任务和验收状态统一维护在[阶段计划](ARGUS-PLAN.md)。

## 已知限制

- 飞书“排查”命令目前只查询 UP 指标，完整调查仍需接入。
- AIOps 报告是编排完成后分段推送，不是逐 token 流式。
- 自动调查的日志覆盖范围取决于 Alloy 采集和 Loki 标签绑定。离线 Mock 结果不能用作现场证据。
- 会话 LRU 与活跃连接计数是单实例状态，多实例需要会话网关 / 粘性路由。
- Web API 使用 API Key，飞书命令已有独立权限校验和审计。各入口尚未统一授权。

---

## 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源。
