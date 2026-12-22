# 第六阶段知识检索联合验收

同一候选 JAR 在压测机五套独立场景通过 23 项功能检查。候选 SHA-256 为 `879b7d91eb2489a5471f8269289884a02fdd04e6def220e43db74acd1df55811`。[逐项结果](cases.csv)及[汇总数据](result.json)可用于复核。全部场景使用合成资料、查询及事件。正式实例、正式数据与回滚资源未改动，未执行压测或外部通知。临时资源已清理。

| 场景 | 结果 | 验证范围 |
|---|---:|---|
| [托管手册](manual.json) | 3/3 | 两实例共享独立 PostgreSQL，使用真实百炼向量。回填、切版、撤回、跨环境权限和引用核对通过。普通聊天和 SSE 均只引用当前版，撤回后无匹配。 |
| [通用上传](upload.json) | 5/5 | HTTP 上传与任务查询、旧版可读、Docker 同卷恢复、发布后新版可读和旧分片回收。使用真实 Milvus 和固定测试向量。 |
| [官方文档联网](official-online.json) | 10/10 | 真实百炼返回 Java 17 来源并读取 Oracle 正文。多主题和正文基线复验通过。PostgreSQL 16 本轮走固定链接。 |
| [官方文档断网](official-offline.json) | 2/2 | 应用开启搜索但所在 Docker 网络无外网。普通聊天和 SSE 均说明在线不可用并返回本地摘要，没有标记在线访问时间。 |
| [告警回放](alerts.json) | 3/3 | 真实 PostgreSQL 及告警服务层，模型和指标为合成夹具。绑定事件只带当前手册，无绑定事件没有私有手册，分析与恢复关联同一事件。 |

## 检索质量

在独立语料上运行 24 条有答案和 4 条无答案的问题，每种模式各执行一遍。核对返回的文档 ID、版本、正文与环境，未发现过期引用或跨环境命中。P95 为低并发串行验收样本，未做容量推断。

| 模式 | 首位命中 | 前三命中 | 无答案却返回结果 | P95 |
|---|---:|---:|---:|---:|
| bm25 | 17/24 | 21/24 | 1/4 | 18.5 ms |
| vector | 23/24 | 24/24 | 1/4 | 237.0 ms |
| hybrid | 24/24 | 24/24 | 1/4 | 244.4 ms |

三种模式均在 TLS 证书轮换问题上返回了无关资料。公开内容只在显式工具路径验证，负例检查了夹带内部字段与错误版本的拒绝。本轮没有做出网抓包，也没有重新验证真实模型告警全过程。历史真实模型报告保留原构建关联。PostgreSQL 动态召回率、更多独立无答案语料和正式启用向量的门槛仍待补充。

## 复验入口

- 手册以 `python3 -B deploy/verify_manual_multi.py --jar <jar> --dashscope --joint-chat` 运行，使用包内合成语料。
- 官方文档以 `python3 -B deploy/verify_official_search.py <jar>` 运行真实联网验收。增加 `--offline` 使用独立无外网的 Docker 网络复验。
- 上传按[完整 HTTP 验收报告](../20261220-upload-http/summary.md)准备验收 ZIP，运行 `deploy/verify_upload_version_http.py`。
- 告警以 `deploy/verify_alert_manual_joint.py` 运行，验收 ZIP 含 `AlertManualJointProbe`、`AlertManualReplayTest` 的编译产物和缺少的测试依赖，候选 JAR 无验收类。
