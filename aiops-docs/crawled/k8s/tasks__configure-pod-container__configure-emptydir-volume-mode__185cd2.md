> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/configure-pod-container/configure-emptydir-volume-mode.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页介绍如何使用 `mode` 字段在 `emptyDir` 卷目录上设置 Unix 权限位。

##

你需要在 API 服务器**和** kubelet 上启用 `EmptyDirVolumeMode`
[特性门控](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/)。

## 创建使用带自定义权限 emptyDir 卷的 Pod {#create-pod}

`emptyDir.mode` 字段允许你在卷目录上设置 Unix 权限位
（八进制范围从 `0000` 到 `01777`）。如果未指定，目录将以默认的
`0777` 权限创建。

例如，要创建一个设置了粘滞位（sticky bit）的共享 `/tmp` 目录，
使得只有文件所有者可以删除自己的文件：

1. 在你的集群上创建 Pod：

   ```shell
   kubectl apply -f https://k8s.io/examples/pods/emptydir-volume-mode.yaml
   ```

2. 验证 Pod 正在运行：

   ```shell
   kubectl get pod emptydir-mode-demo
   ```

3. 检查已挂载卷的权限：

   ```shell
   kubectl exec emptydir-mode-demo -- ls -ld /tmp
   ```

   输出类似于：

   ```none
   drwxrwxrwt 2 root root 4096 Jul 28 00:00 /tmp
   ```

   末尾的 `t` 确认粘滞位已设置。

4. 删除你为这个练习创建的 Pod：

   ```shell
   kubectl delete pod emptydir-mode-demo
   ```

##

- 了解更多关于 [`emptyDir` 卷](/zh-cn/docs/reference/storage/volume-types/#emptydir)的信息
