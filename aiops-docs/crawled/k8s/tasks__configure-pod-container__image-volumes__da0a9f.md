> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/configure-pod-container/image-volumes.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页展示了如何使用镜像卷配置 Pod。此特性允许你在容器内挂载来自 OCI 镜像仓库的内容。

##

- 容器运行时需要支持镜像卷特性
- 你需要能够在主机上执行命令
- 你需要能够进入 Pod 执行命令

## 运行使用镜像卷的 Pod   {#create-pod}

为 Pod 启用镜像卷的方式是：在 `.spec` 中将 `volumes[*].image`
字段设置为一个有效的镜像并在容器的 `volumeMounts` 中消费此镜像。例如：

1. 在你的集群上创建 Pod：

   ```shell
   kubectl apply -f https://k8s.io/examples/pods/image-volumes.yaml
   ```

2. 挂接到容器：

   ```shell
   kubectl exec image-volume -it -- bash
   ```

3. 查看卷中某个文件的内容：

   ```shell
   cat /volume/dir/file
   ```

   输出类似于：

   ```none
   1
   ```

   你还可以查看不同路径中的另一个文件：

   ```shell
   cat /volume/file
   ```

   输出类似于：

   ```none
   2
   ```

## 进一步阅读

- [`image` 卷](/zh-cn/docs/reference/storage/volume-types/#image)

## 使用 `subPath`（或 `subPathExpr`）

从 Kubernetes v1.33 开始，使用 `image` 卷特性时，可以利用
[`subPath`](/zh-cn/docs/concepts/storage/volumes/#using-subpath) 或
[`subPathExpr`](/zh-cn/docs/concepts/storage/volumes/#using-subpath-expanded-environment)。

1. 在你的集群上创建 Pod：

   ```shell
   kubectl apply -f https://k8s.io/examples/pods/image-volumes-subpath.yaml
   ```

2. 挂接到容器：

   ```shell
   kubectl exec image-volume -it -- bash
   ```

3. 检查卷中 `dir` 子路径下的文件的内容：

   ```shell
   cat /volume/file
   ```

  输出类似于：

   ```none
   1
   ```
