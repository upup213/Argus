# 百炼官方文档搜索隔离验收

2026-12-20 使用 Java 17 构建并在压测机独立 Docker 实例验收。候选包 SHA-256 为 `2f15eabaa4e9c3dfcd8c5bda66d267bcab9132e43a6b977b49aa274cd7aa4355`，本机与远端一致。未发布，未使用正式数据库、回滚资源或真实业务问题。临时容器、网络及上传目录已清理。

## 复验结果

- [本机结果](local.json) 中 25 项定向测试通过，零跳过。覆盖受限输入、错误版本、伪造域名、凭据隔离、空来源、不可用降级、固定链接检查及真实百炼调用。普通聊天与 SSE 的目录回归使用 MockMvc。
- [压测机结果](result.json) 中 7 项通过。普通聊天与 SSE 均通过百炼搜索找到目录外的 Java 17 CompletableFuture，返回 Oracle 版本页面及访问时间。两个入口均拒绝夹带 traceId 的主题和不支持的 Java 8。SSE 检查完成消息。
- PostgreSQL 16 锁等待在压测机通过固定链接取得官方正文。本机最终构建测试中在线路径不可用，返回本地摘要，未标记访问时间。此项只验证回退，不能据此认定百炼稳定召回 PostgreSQL。远端负例检查响应，调用前拦截由本地替身验证，未做出网抓包。

## 复现

参考[工具说明](../../../../ARGUS-MANUALS-6.md#百炼联网搜索)。设置 DASHSCOPE_API_KEY、ARGUS_OFFICIAL_SMOKE=true、ARGUS_DOCS_SEARCH_SMOKE=true 后在 Java 17 下运行以下命令，测试会调用真实服务。

```sh
mvn -B -Djacoco.skip=true -Dtest=OfficialDocsSearchToolTest,DashScopeDocsTest,ManualSearchToolTest,PlanEnforcementInterceptorTest package
python3 deploy/verify_official_search.py target/argus-1.0-SNAPSHOT.jar
```

第二条在独立 Docker 主机执行。外部搜索结果会变化。当前不支持任意问题直接出网、跨主题检索及历史正文变化对比。
