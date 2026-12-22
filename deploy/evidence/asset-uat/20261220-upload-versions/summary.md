# 通用上传索引版本切换

候选 JAR SHA-256 为 `5ea983584ff570e39db50f019ae6dcff89ae55cdbf43bea24c94e91dbead698b`。本机 Java 17 构建，压测机验证了相同候选。正式部署、原集合和回滚资源均未变更。

- [压测机结果](result.json) 四项通过。全新 Milvus 2.5.10 容器使用独立集合。首版发布后可查询。新版的两个写入批次每完成一批，查询都只返回完整旧版。发布后查询只返回新版。重新打开持久化状态后仍只查到新版。验收调用真实 Milvus 搜索与写入，向量使用合成固定向量。临时容器、网络以及上传和状态文件已清理。验收镜像保留供复用。
- [本机回归](local.json) 26 项通过。合成短写验证了失败时基线不动，补写的批次不会与前次片段混用。覆盖同名新任务替代、持久状态重载、恢复待处理任务和队列满时保留任务。未在压测机注入故障。
- 压测机探针在服务层运行，未走完整应用 HTTP 上传接口，也未验证浏览器、持久卷下的应用容器重启和多实例。当前启用范围为单实例。隐藏的旧分片和不完整分片尚无定期回收。

## 复现

在 Java 17 下执行 `mvn -B -Djacoco.skip=true -Dtest=UploadTaskRecoveryTest,UploadVersionsTest,VectorIndexServiceTest,BatchPartitionTest package`。从 `target/test-classes` 将 `org/example/service/UploadVersionMilvusProbe*.class` 按相对路径打成 ZIP。在独立 Docker 主机准备测试 Milvus 2.5.10 和 `eclipse-temurin:17-jre`，运行 `python3 deploy/verify_upload_version_milvus.py <candidate.jar> <probe.zip> <milvus-image>`。脚本不发布端口、不读取生产数据、不调用模型商。

[启用方式和回滚限制](../../../../ARGUS-MANUALS-6.md#通用文件上传的索引发布)。
