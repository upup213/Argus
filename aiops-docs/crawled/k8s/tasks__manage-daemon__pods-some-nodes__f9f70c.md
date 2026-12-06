> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/manage-daemon/pods-some-nodes.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页演示了你如何能够仅在某些上作为

的一部分运行。

##

## 仅在某些节点上运行 Pod    {#running-pod-on-some-nodes}

设想一下你想要运行 ，
但你只需要在配备了本地固态 (SSD) 存储的节点上运行这些守护进程 Pod。
例如，Pod 可以向节点提供缓存服务，而缓存仅在低延迟本地存储可用时才有用。

### 第 1 步：为节点打标签

在配有 SSD 的节点上打标签 `ssd=true`。

```shell
kubectl label nodes example-node-1 example-node-2 ssd=true
```

### 第 2 步：创建清单

让我们创建一个 ，
它将仅在打了 SSD 标签的上制备守护进程 Pod。

接下来，使用 `nodeSelector` 确保 DaemonSet 仅在 `ssd` 标签设为 `"true"` 的节点上运行 Pod。

### 第 3 步：创建 DaemonSet

使用 `kubectl create` 或 `kubectl apply` 从清单创建 DaemonSet。

让我们为另一个节点打上标签 `ssd=true`。

```shell
kubectl label nodes example-node-3 ssd=true
```

节点打上标签后将自动触发控制平面（具体而言是 DaemonSet 控制器）在该节点上运行新的守护进程 Pod。

```shell
kubectl get pods -o wide
```

输出类似于：

```console
NAME                              READY     STATUS    RESTARTS   AGE    IP      NODE
<daemonset-name><some-hash-01>    1/1       Running   0          13s    .....   example-node-1
<daemonset-name><some-hash-02>    1/1       Running   0          13s    .....   example-node-2
<daemonset-name><some-hash-03>    1/1       Running   0          5s     .....   example-node-3
```
