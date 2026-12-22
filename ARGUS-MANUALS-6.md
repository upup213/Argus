# 阶段 6 内部手册版本管理

手册按环境与手册 ID 保存。草稿版本不可变，发布、切换、撤回和回滚会记录操作人和生效版本变化。API 沿用资产环境权限及应用 API Key。写权限可管理草稿，读权限可读取当前生效版本。

| 操作 | API |
| --- | --- |
| 管理列表 | `GET /api/manuals?env={env}` |
| 新建草稿 | `POST /api/manuals/{id}/versions?env={env}`，请求体含 `title` 和 `markdown` |
| 获取版本历史 | `GET /api/manuals/{id}/versions?env={env}&limit=20`。仅环境写入者可用，按版本倒序返回标题、作者和创建时间。下一页使用上一页末尾的版本作为 `before`。 |
| 查看指定草稿 | `GET /api/manuals/{id}/versions/{version}?env={env}` |
| 发布或回滚 | `PUT /api/manuals/{id}/active?env={env}&expected={generation}&version={version}` |
| 撤回 | `DELETE /api/manuals/{id}/active?env={env}&expected={generation}` |
| 读取生效手册 | `GET /api/manuals/{id}?env={env}` |
| 检索 | `GET /api/manuals/search?env={env}&query={query}&limit={limit}&mode={mode}`。默认 `bm25`，也可显式请求 `vector` 或 `hybrid`。 |

新手册的状态代数为 0。状态变更时提供列表返回的当前代数，陈旧代数返回 HTTP 409。撤回后，生效读取返回 HTTP 404，草稿和审计保留。可以重新发布旧版本完成回滚。

发布前按现有规则切分手册并验证 BM25 索引可构建，分片和生效指针在同一事务提交。构建失败时旧版保持生效。检索每次在 PostgreSQL 读取授权环境的生效版本集合，仅在集合完全一致时复用该环境的 BM25 索引。未命中时在同一数据库快照内读取分片并构建索引。进程缓存最多保留八个环境，不缓存查询结果。返回手册 ID、版本和分片编号。切换或撤回提交时删除旧分片及其向量并失效本进程的环境缓存；已经开始的检索按其读取快照完成。旧版正文及审计仍保留，回滚时重建索引。

此接口最多处理每环境 2000 个生效分片。超过上限返回 HTTP 503，避免部分检索结果被当成完整结果。部署早期若已有生效手册但尚未建立分片，用当前状态代数重新发布同一版本即可补齐索引，生效版本与审计不变。

托管手册使用独立的关键词入口。普通聊天和 SSE 可用明确问法 `查手册 环境=prod 连接池`，返回匹配片段及版本出处。这两个入口复用请求级只读工具 `searchManagedManuals`，使用当前资产身份校验环境。没有匹配时直接返回，避免将该查询转给模型或现场调查。

## 启用向量与混合检索

该功能默认关闭，通过环境允许名单显式启用。每个 Argus 实例可选 `ollama` 或 `dashscope`，共用手册库的实例应使用相同配置。选 Ollama 时，Argus 通过自身网络命名空间的 `127.0.0.1` 请求模型。容器安装应让 Ollama 与 Argus 共享回环网络，关闭 Ollama 云功能并限制出网。提前准备批准使用的本地模型，运行期间保持标签指向固定版本。

| 环境变量 | 合成测试值 | 作用 |
| --- | --- | --- |
| `ARGUS_MANUAL_VECTOR_ENVIRONMENTS` | `real-vector,vector-shadow` | 环境允许名单，留空关闭 |
| `ARGUS_MANUAL_VECTOR_PROVIDER` | `ollama` 或 `dashscope` | 提供方，默认 `ollama` |
| `ARGUS_MANUAL_VECTOR_PORT` | `11434` | 回环 Ollama HTTP 端口 |
| `ARGUS_MANUAL_VECTOR_MODEL` | `all-minilm:22m` 或 `text-embedding-v4` | Ollama 使用已安装标签。DashScope 留空时选 `text-embedding-v4` |
| `ARGUS_MANUAL_VECTOR_DASHSCOPE_HOST` | `dashscope.aliyuncs.com` | DashScope 官方 HTTPS 主机名。使用与 Key 匹配的地域或工作空间 |
| `DASHSCOPE_API_KEY` | 由凭据配置注入 | 已启用 DashScope 时用于鉴权 |
| `ARGUS_MANUAL_VECTOR_REVISION` | Ollama 模型完整摘要或 `dashscope-v4-1024` | 索引版本标识。换模型时更新，并逐份重建 |
| `ARGUS_MANUAL_VECTOR_DIMENSION` | `384` 或 `1024` | 应与所选模型输出维数相同 |
| `ARGUS_MANUAL_VECTOR_MINIMUM_COSINE` | `0.35` | 向量入选门槛，应按自有语料验证 |

向量存入同一 PostgreSQL，使用余弦相似度排序。混合模式把最多 30 条向量候选和 30 条 BM25 候选按排名融合，并按分片去重。模式明确由检索 API 参数选择，已有聊天、SSE、只读工具及告警手册查询保持 BM25。此方式没有共享 Milvus、Redis 向量缓存或远程模型回退。

启用 DashScope 时，手册分片和向量查询文本会发送至配置的百炼服务。仅向允许外发的环境开启。检索及发布失败时均不会自动切换提供方。

开启或更换提供方、模型、地域、维数后，对每份已生效手册使用原版本和当前代数重新发布，补建对应向量，内容、代数和审计记录保持原样。指定向量或混合模式时，存在缺失或不兼容索引会返回 HTTP 409。提供方不可用或向量校验失败会返回 HTTP 503，发布会保持旧版及其索引。可显式使用 BM25 查询。如果要停用向量，清空允许名单。数据库为每个分片保存一份当前向量，切回旧提供方时也要回填。

新表由应用启动时执行包内资产 SQL 创建。保留原有手册正文而降级到旧版不会删除该表。旧版写入过生效指针后，重新启用向量前需核对生效索引并执行同版本重建。当前为小规模手册库的同步发布与精确排序，每环境沿用 2,000 个分片上限。大规模索引任务和回填运维仍需独立验收。

### 隔离回填和双实例复验

在 Docker 验收机上准备候选 JAR、已下载 `all-minilm:22m` 的 Ollama 模型目录，以及本机已有的 Ollama、PostgreSQL 16 Alpine、Temurin 17 JRE、Python 3.12 Alpine 镜像。以下命令仅用于合成手册验收。

```text
python3 deploy/verify_manual_multi.py --jar /path/to/candidate.jar --models /path/to/models --ollama-image <preloaded-image>
```

脚本创建独立数据库和内部网络。两个 Argus 进程使用自己的 HTTP 端口和内存索引，共用 Ollama 的回环网络与测试数据库，不映射宿主机端口。它先在关闭向量时发布两份手册，再打开向量、逐份回填，核对生效版本、代数和审计计数。第二个实例预热旧版索引之后，从第一个实例发布、撤回、回滚并交叉查询。脚本也会使用同一测试模型变更配置中的索引修订标识，检查不兼容索引返回 409 并在重建后恢复。该步骤验证索引版本保护，中文效果和不同嵌入模型之间的切换需要独立评测。

### 中文检索基线

在上述命令末尾加 `--zh-fixture deploy/fixtures/manual_search_zh.json`，会在 KB-07 后清除试跑手册的生效状态，再运行 KB-08。语料有八份合成手册和十六条标注查询，每种模式输出逐条排名、首位命中和前三命中。评测也检查已校验的版本引用、跨环境精确匹配对照，以及切版和撤回后的引用。排名指标记录表现，引用或权限检查失败会中止复验。此语料可用于对比实验，正式选型仍需更大、独立的中文语料。

模型对照时，在同一模型目录预置 `all-minilm:22m` 和 `qwen3-embedding:0.6b`，并追加 `--holdout deploy/fixtures/manual_search_zh_holdout.json --qwen-digest <完整模型清单SHA-256>`。同一个容器运行时先测 MiniLM，再用 Qwen 对同一批生效手册重建索引，保持文档与版本不变。输出包括原查询、独立改述和无匹配问题，以及预热后单次 HTTP 请求的耗时中位数和 P95。两种模型统一使用当前的 0.35 余弦门槛。无匹配查询返回内容的比例用于观察误召回。

DashScope 使用相同的内置合成语料和查询。先在进程环境注入测试 Key，确保验收容器可以访问选定服务的 HTTPS 端点。脚本只启动隔离 PostgreSQL、两个 Argus 实例和探测容器，无宿主机端口映射。

```text
python3 deploy/verify_manual_multi.py --jar /path/to/candidate.jar --dashscope
```

脚本检查缺失索引、同版本回填、双实例切版和撤回、权限、引用及检索表现。两套脚本的串行小样本数据用于对照，不能作为生产性能承诺。

## 官方文档目录

普通聊天和 SSE 共用只读工具 `searchOfficialDocs`。输入 `查官方文档 PostgreSQL 16 锁等待` 或 `查官方文档 Java 17 线程池`，按组件、版本和主题别名精确匹配。PostgreSQL 16 支持锁、监控与超时，17 支持锁。Java 17 支持线程池和 HttpClient。未收录的版本或主题直接提示无匹配，不自动改查其他版本。

默认返回随包维护的中文摘要和版本链接。设置 `ARGUS_PUBLIC_DOCS_ONLINE=true` 可对命中的固定 HTTPS 地址发起 HEAD 请求，确认返回 HTML 且状态为 200 后标注 UTC 访问时间。禁止跟随跳转。访问失败保留本地摘要并标明未核对。检查只验证链接可用性，网页正文更新不会自动同步摘要。

上述两种目录模式不调用模型。Java 17 下设置 `ARGUS_OFFICIAL_SMOKE=true`，运行 `mvn -Dtest=OfficialDocsSearchToolTest test` 可复验六条链接及本地路由。

### 百炼联网搜索

显式设置 `ARGUS_PUBLIC_DOCS_SEARCH=true` 并提供 `DASHSCOPE_API_KEY`。该开关优先于 `ARGUS_PUBLIC_DOCS_ONLINE`，默认关闭。Compose 透传两个开关，修改后重建应用容器才生效。联网模式会产生百炼模型及搜索调用，切回离线需将两个开关都设为 false。

普通聊天和 SSE 发送同一条命令。可试用 `查官方文档 Java 17 异步任务`、`查官方文档 Java 17 ConcurrentHashMap`、`查官方文档 PostgreSQL 16 锁等待` 或 `查官方文档 PostgreSQL 17 自动清理`。同一组件、同一版本下可用 `、`、中文逗号或英文逗号分隔，最多三个已审核主题，例如 `查官方文档 Java 17 异步任务、线程池`。所有主题都通过本地校验后才会联网。联网模式合并同义主题，各主题独立显示来源和降级状态。扩展表在 `DashScopeDocs.resolve` 及其词表，新增主题不保证有离线摘要。

1. 本地将组件、版本与主题映射为固定公开查询，例如 `Java 17 CompletableFuture API`。不传用户原话、会话、内部手册、资产或日志。额外字段、未知主题与不支持的版本在调用前拒绝。
2. 使用百炼原生接口的 `qwen-plus` 强制联网搜索，指定官方站点，仅使用来源 URL。只对符合版本和路径要求的 Oracle 或 PostgreSQL HTTPS 页面发起无凭据 GET，禁止跳转。搜索响应限 512 KiB、20 秒，正文每页限 2 MiB、8 秒，最多两页。
3. 结果标明百炼搜索或固定官方链接回查。搜索成功且来源不足时可用目录链接补查。仅展示匹配主题的官方原文、标题、URL 与 UTC 访问时间。工具结果的 `bodySha256` 是提取区域文本的指纹。搜索服务不可用或没有可验证正文时，仅在目录有对应条目时提供本地摘要。没有摘要时直接说明原因。
4. 查询结果直接返回，不传给调查模型，不写入对话上下文，不向告警注册。当前由显式指令触发，自动选择工具留待第七阶段。

如需在重启后继续比较正文，设置 `ARGUS_PUBLIC_DOCS_SNAPSHOT_DIR` 指向应用可写目录。Compose 可使用 `/app/official-docs-snapshots`，由命名卷保留。变量为空时关闭持久化。每个组件、版本和公开主题只保留上一次成功观测的官方 URL、指纹和访问时间。URL 相同且指纹变化会提示正文变化，换页会提示重新建立基线。读取失败、离线和较早的并发观测不会覆盖基线。基线按应用实例维护，多实例请使用各自目录。没有正文副本、差异展示或后台轮询。

在有密钥的 Java 17 测试环境设置 `ARGUS_DOCS_SEARCH_SMOKE=true` 并运行 `mvn -Dtest=DashScopeDocsTest test`。隔离 Docker 主机可执行 `python3 deploy/verify_official_search.py /path/to/candidate.jar`。需预置 eclipse-temurin:17-jre、postgres:16-alpine 和 python:3.12-alpine。脚本仅使用合成问题，不发布端口，完成后清理临时容器与网络。

## 管理页面

`/manuals-admin.html` 提供托管手册管理。使用授权环境的写入者身份加载目录，选择两个版本并排查看。可复制旧版到编辑区作为新草稿，也可直接发布历史版本进行回滚。页面不会持久化 API 密钥或资产令牌。

## 从 Git 导入

`deploy/import_manual_from_git.py` 接收本地仓库根目录、提交或引用、仓库内 Markdown 路径及目标环境。文件从已提交的 Git 对象读取。设置 `ARGUS_MANUAL_API_KEY`、`ARGUS_MANUAL_ASSET_USER` 和 `ARGUS_MANUAL_ASSET_TOKEN` 后运行以下命令。

```text
python deploy/import_manual_from_git.py --repo /path/to/repo --repository-id ops-docs --revision HEAD --source docs/pool.md --base-url http://127.0.0.1:9900 --environment lab --manual-id pool --title Pool
```

默认只生成草稿。审核后可在页面发布，或在导入时加 `--publish-expected` 并指定当前状态代数。发布发生冲突时，新草稿仍保留，生效版本保持不变。仓库标识、完整提交号和源文件路径随草稿在同一事务保存，环境写入者可从版本历史查看。来源字段由导入者提交。平台记录来源声明及提交人，未独立核验远端仓库。

## 告警调查

Supervisor 路径可以从托管目录获取候选排障步骤。默认没有绑定，跳过检索。由运维人员设置可信的指标目标与环境映射，例如：

```yaml
argus:
  manuals:
    alert:
      bindings:
        - job: seckill
          instance: seckill-01
          environment: lab
```

仅当 `job` 和 `instance` 精确匹配且映射唯一时，才检索对应环境。告警若自带不同的环境标签，跳过检索。事件轨迹 `managed-manual` 记录状态及命中手册的 ID、版本和分片号，不记录正文。命中的有限片段作为待核验的参考进入既有模型调查流程，配置绑定前应确认对应环境允许将手册片段交给该调查模型。事件直出模式不受影响。

通用上传和共享向量库保持独立。关键词检索无需向量调用。

本地回放用例 `AlertManualReplayTest` 使用专用 PostgreSQL 和回环指标服务。向 `ARGUS_REPLAY_JDBC` 提供本机新建的 `argus_replay_*` 数据库地址后，可运行 `mvn -Dtest=AlertManualReplayTest test`。夹具验证新版可见、旧版及无绑定手册不可见、分析成功和同一事件恢复。模型回复和指标样本均为合成数据。


## 通用文件上传的索引发布

在单实例验收环境设置 `ARGUS_UPLOAD_VERSIONS_DIR`，例如 Compose 中的 `/app/upload-versions`。默认未开启，已有上传接口继续使用原流程。新目录必须位于原上传目录之外，使用持久卷，每个目录绑定一个 Milvus 集合且只允许一个应用实例持有。启用时请使用单独的集合或在确认没有其他写入者与旧版应用查询后使用原集合。此能力用于通用文件的向量检索，托管手册和现有运行手册 BM25 的发布流程各自独立。

- `POST /api/upload` 返回任务 ID。新版文件先写入独立的暂存文件。用 `GET /api/index/tasks/{taskId}` 查询索引状态。文件上传完成时旧版仍可查。
- 检索在 Milvus 查询时过滤未发布分片。所有批次写入条数都正确后才更新持久化的可见版本。切换前已发出的查询仍可使用其原来的版本，切换后发起的查询使用新版本。首次成功切换也会隐藏该路径的旧上传切片。
- 拒绝空切片和不完整批次。同名上传按最后一次成功暂存的提交处理，旧任务不能覆盖新任务。应用启动会恢复仍在等待或执行中的最新任务。每次重试使用新的向量写入标识，避免前次部分写入混入。
- 可见版本记录保存在挂载目录，必须与 Milvus 数据一起保留和备份。回到旧应用时不要直接连接已写有版本化分片的集合，旧应用缺少过滤，可能读到未发布内容。应切回原集合及其配套文件。当前无多实例共享状态。


### 回收隐藏的版本分片

单实例可显式设置 `ARGUS_UPLOAD_VERSIONS_CLEANUP=true` 开启回收。默认关闭。`ARGUS_UPLOAD_VERSIONS_MINIMUM_AGE` 默认 `PT24H`，以写入尝试记录的创建时间为起点。启用后每 10 分钟最多处理 50 条符合条件的记录。活跃版本、正在写入的版本和已发出查询仍引用的版本会被保留。删除失败保留标记，后续重试。新上传的写入尝试会记录可回收来源，升级前已成为历史且没有标记的分片、兼容旧路径的上传向量、以及暂存文件不在自动回收范围。回收后如果要回退，应按上文切回原集合与配套文件。
