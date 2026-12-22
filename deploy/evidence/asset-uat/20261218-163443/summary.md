# Argus 5.1 与 5.2 联合验收

运行编号为 20261218-163443，日期为 2026-12-18。原验收证据保持原样。

## 结论

- **5.1 暂不签署。** 本轮仅补 E2E-05、REG-03，两项均为 BLOCKED。原 8 项修复通过记录沿用。正式 5.1 普通聊天与 SSE 均返回正确资产，响应回显请求 ID。隔离回放的两次查询前后，告警均处于 running，后续经 Supervisor、Planner、Executor 分析成功，并恢复到同一事件 `2005f896-b8d4-45f0-b535-2cccde019fbb`。
- **5.2 本轮隔离功能验收通过。** 12 项 PASS，0 项 FAIL，2 项范围外检查 NOT_RUN。完成浏览器管理流程、跨机依赖和迁移历史、真实快照匹配、权限、版本冲突、整批回滚及升级后读取。5.2 未发布到正式远端。

5.1 的证据缺口是对每个请求同时覆盖模型、Planner、Executor、Prometheus、Loki 的实际调用观测。响应回显、告警事件轨迹和本地 mock 都无法填补这个缺口。本轮未修改正式部署来安装观测工具。普通聊天与 SSE 的请求 ID 见 remote-51.json，隔离回放请求 ID 和步骤见 replay-51-active.json。

## 版本、环境和边界

- Maven 应用版本为 `1.0-SNAPSHOT`，阶段由发布构建区分。源码 HEAD 为 `9b4b2d6804fbca1618627b3eb37e2d4ade8c0b75`。工作区状态、diff 统计及原有 JAR 记录见 baseline.json。构建包含未提交工作区内容。
- 远端 5.1 SHA-256 为 `3b93ed195e5a0e4d87479f4dc998f7b289481a6667ef300884f4ff9b1766a6fc`。本地验收 5.2 SHA-256 为 `2964cf9f96f33eab30199b95b62e480896c437e35e8f891593cea7230c3a4f19`。
- 5.2 使用本地完整应用 JAR、回环 HTTP、独立 PostgreSQL。5.1 隔离回放运行在 HOST_AGENT 的临时容器和专属 PostgreSQL 数据库。HOST_SERVICE 只读确认运行健康的秒杀服务。实际快照只保留 job、instance、health，并核对目标主机匹配 HOST_SERVICE。
- 未启动本地 Milvus，完整应用使用惰性初始化。隔离迁移由测试流程显式执行两版包内 SQL，旧事件完全一致。旧资产仅多出值为 null 的 targetService，原字段与版本均一致。完整包默认启动时的自动建表未独立复验，HTTP 夹具运行了 schema 初始化器。
- 未压测、未注入业务或数据库故障、未发送外部通知。5.1 合成告警只投递到禁用飞书的隔离实例。未更改正式配置、正式资产、容器、数据库或回滚资源。正式冒烟使用新的会话 ID。
- SSH 认证前校验既有指纹记录。首次指纹仍未独立核实。报告未保留真实主机地址、抓取地址或远端凭据。

## 复跑与定位

1. 在新建的回环 PostgreSQL 准备独立测试库。设置 ARGUS_UAT_JDBC、ARGUS_UAT_EVIDENCE、ARGUS_UAT_LEGACY_SCHEMA 和 ARGUS_UAT_NO_FAULT_INJECTION=true，运行 Maven 的 AssetHttpAcceptanceTest 与 SessionStoreSelectionTest。核对 IMP-01 至 IMP-04 和 requests.jsonl。
2. 在独立 Postgres 运行两版 JAR 包内 db/alert-events-schema.sql 与 db/assets.sql。沿用同一个隔离库，先启动 5.1，写两个服务、三个主机、两个部署和一条告警哨兵，记录读取结果。启动 5.2 后用相同 ID 查询并比较。
3. 用 Chrome 打开隔离实例的 /assets-admin.html，填入隔离写账号。预览依赖清单，提交并确认查询为空，随后审批及查询。将数据库部署从 db-host-old 迁到 db-host-new，以迁移前 UTC 时间查询旧主机，再创建恢复候选，确认待审无变化，审批后回到旧主机并增加历史版本。
4. 在页面预览 prometheus-snapshot.json。为 app-dep 显式指定 job=seckill 和 instance=seckill-01，分别改错任一标签验证无变更，精确匹配后提交审批并核对 Loki 不变。只读账号验证历史与预览 403，越环境查询 403。
5. 提交陈旧版本候选，再正常更新目标版本，审批旧候选应返回 409。整批回滚场景先确认页面拒绝带冲突的预览，再用隔离 API 批量提交新主机和引用缺失服务的部署。用页面审批返回 400，复核两资产均不存在、两候选仍待审，然后拒绝整个批次。
6. 5.1 正式冒烟前为各请求生成不同 X-Trace-Id。隔离回放投递 firing，等事件状态 running 后发送普通聊天和 SSE，确认资产响应，再等待分析完成并投递 resolved，校验响应和事件详情中的 ID 一致。只有补齐五类调用的完整请求级可观测证据才能关闭两个阻塞项。

## 清理记录

两次远端隔离回放容器和专属数据库均已移除。本地 5.2 和 PostgreSQL 已停止，隔离数据与构建产物留在本地临时目录以供追溯。恢复了工作区原有的 5.1 target JAR。没有变更远端 5.1 和回滚资源。详见 cleanup.json 和两份 replay 证据。

逐项判定见 cases.csv。浏览器截图为 01 至 14，浏览器请求 URI、HTTP 状态和 trace ID 见 browser-results*.json。测试自动化在调试过程中分段续跑，所有提交和审批均在同一专属数据库进行。
