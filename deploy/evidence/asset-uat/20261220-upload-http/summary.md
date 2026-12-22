# 通用上传 HTTP 与持久卷验收

候选 JAR SHA-256 为 `879b7d91eb2489a5471f8269289884a02fdd04e6def220e43db74acd1df55811`。本机与压测机对照一致。本机 [28 项定向测试](local.json) 通过。压测机 [5 项隔离检查](result.json) 通过。

1. 通过真实 `POST /api/upload` 传入合成 Markdown，用 `GET /api/index/tasks/{taskId}` 确认完成，检索只返回首版。
2. 测试夹具暂停队列接收，提交同名新版并确认等待状态，检索仍只返回旧版。
3. 正常停止、删除并替换应用容器，挂载同一个 Docker 命名卷。恢复任务后，同一任务 ID 成功，新版可检索。
4. 启用测试用即时回收，确认过期来源的删除成功后标记只剩活跃版本，检索仍返回新版。本机单测覆盖持有旧版视图的在途读请求、仍在写入的版本和删除失败重试。
5. 再次替换容器，确认已完成任务和新版引用持续可用。

启用真实 Milvus 2.5.10。测试夹具使用固定向量和独立只读探针，避免把合成文档发给模型商。探针通过正式检索服务读结果，测试控制器没有打进候选 JAR。脚本只使用 Docker 内部网络，未对正式环境注入故障、压测或发送通知。正式服务和回滚资源未改动，临时容器、卷、网络及上传文件已清理。验收未覆盖现有部署迁移或多实例共享状态。

## 复现

Java 17 执行 `mvn -B -Djacoco.skip=true -Dtest=UploadVersionCleanupTest,UploadTaskRecoveryTest,UploadVersionsTest,VectorIndexServiceTest,BatchPartitionTest package`。从 `target/test-classes` 将 `argus/uat/UploadHttpFixture*.class` 按相对路径打成 ZIP。在具备 Milvus 2.5.10、`python:3.12-alpine` 和 `eclipse-temurin:17-jre` 的独立 Docker 主机执行 `python3 -B deploy/verify_upload_version_http.py <candidate.jar> <fixture.zip> <milvus-image>`。

[启用方式与限制](../../../../ARGUS-MANUALS-6.md#通用文件上传的索引发布)。
