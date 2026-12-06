> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/configure-pod-container/configure-bind-mount-options.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页展示如何为 Pod 中的卷挂载应用与安全相关的绑定挂载选项（`noexec`、
`nodev`、`nosuid`）。

##

你需要在 API 服务器**和** kubelet 上启用 `VolumeBindMountOptions`
[特性门控](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/)。容器运行时还必须支持
CRI `Mount` 消息中的 `mount_options` 字段。

## 创建带绑定挂载选项的 Pod {#create-pod}

`.spec.containers[*].volumeMounts[*].bindMountOptions` 字段接受一组绑定挂载标志。
允许的取值为 `noexec`、`nodev` 和 `nosuid`。

例如，要在 `/tmp` 处挂载一个带有 `noexec` 和 `nosuid` 的 emptyDir 卷，
使得二进制文件无法被执行，并且忽略 set-user-ID 位：

1. 在你的集群上创建 Pod：

   ```shell
   kubectl apply -f https://k8s.io/examples/pods/bind-mount-options.yaml
   ```

2. 验证 Pod 正在运行：

   ```shell
   kubectl get pod bind-mount-options-demo
   ```

3. 检查该卷的挂载选项：

   ```shell
   kubectl exec bind-mount-options-demo -- mount | grep /tmp
   ```

   输出的挂载选项中应包含 `noexec` 和 `nosuid`。

4. 验证在该挂载上执行二进制文件会失败：

   ```shell
   kubectl exec bind-mount-options-demo -- sh -c 'cp /bin/ls /tmp/ls && /tmp/ls'
   ```

   输出类似于：

   ```none
   sh: /tmp/ls: Permission denied
   ```

5. 删除你在本练习中创建的 Pod：

   ```shell
   kubectl delete pod bind-mount-options-demo
   ```

##

- 进一步了解卷的[绑定挂载选项](/docs/concepts/storage/volumes/#bind-mount-options)
