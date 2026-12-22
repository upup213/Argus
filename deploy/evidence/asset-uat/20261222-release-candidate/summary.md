# Argus 发布候选固化复验

本报告记录从固定 Git 提交重新构建的发布候选。构建没有使用正式部署，也没有修改正式资源。

- Git 提交：9a2906e4745b1a757e8aac12df59fb8f046bbe4a
- 分支：codex/release-candidate-20261221
- 构建命令：mvn -B clean verify
- JAR：argus-1.0-SNAPSHOT.jar
- JAR SHA-256：19840e10f638fdae62b0e2881ea99bee1e7e84df63474bec71f48b5cf129fdbc
- JAR 大小：118019217 bytes
- 源码清单 SHA-256：9204c14be64850c7fdaa353d4097335ec8ad0245b5be6a5d2fc7536c8e013764
- 测试结果：221 tests, 0 failures, 0 errors, 18 skipped

## 复验含义

这里的复验是从该固定提交重新构建，再执行同一套单元测试和覆盖率门禁，确认运行产物确实来自已记录源码。它不能替代正式发布前的独立 Compose 验收，本次构建未部署。压测机实际使用同提交的[第二次完整构建](../20261222-155239/summary.md)。

## 已知限制

构建日志包含 JaCoCo 对当前 Java 运行时类版本的兼容性警告。Maven verify 最终成功，覆盖率检查通过。模型失败重试、积压观测、正式版本绑定和外部通知仍按主计划保留为未完成项。
