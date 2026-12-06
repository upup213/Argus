> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tutorials/kubernetes-basics/expose/expose-intro.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

##

* 了解 Kubernetes 中的 Service
* 了解标签（Label）和选择算符（Selector）如何与 Service 关联
* 用 Service 向 Kubernetes 集群外公开应用

本教程中的 Shell 命令使用 POSIX Shell 语法，
大多数 Linux 和 macOS 系统的默认 Shell（例如 bash、zsh 或 sh）都支持这种语法。
Windows 用户必须使用兼容 POSIX 的 Shell，例如
[适用于 Linux 的 Windows 子系统（WSL）](https://learn.microsoft.com/en-us/windows/wsl/install)
或 [Git Bash](https://gitforwindows.org/)，才能按本文所述的方式运行这些命令。
使用 `export`、`$()` 以及类似构造的命令 **不兼容** PowerShell 或 Windows Command Prompt。

## Kubernetes Service 概述   {#overview-of-kubernetes-services}

Kubernetes [Pod](/zh-cn/docs/concepts/workloads/pods/) 是有生命期的。
Pod 拥有[生命周期](/zh-cn/docs/concepts/workloads/pods/pod-lifecycle/)。
当一个工作节点停止工作后，在节点上运行的 Pod 也会消亡。
[ReplicaSet](/zh-cn/docs/concepts/workloads/controllers/replicaset/)
会自动地通过创建新的 Pod 驱动集群回到期望状态，以保证应用正常运行。
换一个例子，考虑一个具有 3 个副本的用作图像处理的后端程序。
这些副本是彼此可替换的。前端系统不应该关心后端副本，即使某个 Pod 丢失或被重新创建。
此外，Kubernetes 集群中的每个 Pod 都有一个唯一的 IP 地址，即使是在同一个 Node 上的 Pod 也是如此，
因此需要一种方法来自动协调 Pod 集合中的变化，以便应用保持运行。

**Kubernetes 的 Service 是一个抽象层，它所定义的是 Pod 的一个逻辑集合，
并为这些 Pod 支持外部流量公开、负载平衡和服务发现。**

Kubernetes 中的 [Service](/zh-cn/docs/concepts/services-networking/service/)
是一种抽象概念，它定义的是 Pod 的一个逻辑集合和一种用来访问 Pod 的协议。
Service 使从属 Pod 之间的松耦合成为可能。
和所有 Kubernetes 对象清单一样，Service 用 YAML 或者 JSON 来定义。
Service 下的一组 Pod 通常由一个**标签选择算符**来标记
（请参阅下面的说明来了解为什么你可能想要一个 `spec` 中不包含 `selector` 的 Service）。

虽然每个 Pod 都有唯一的 IP 地址，但如果没有 Service，这些 IP 地址不会公开到集群外部。
Service 允许你的应用接收流量。通过在 Service 的 `spec` 中指定 `type`，
可以以不同的方式公开 Service：

* **ClusterIP**（默认）- 在集群的内部 IP 上公开 Service。
  这种类型使得 Service 只能从集群内访问。

* **NodePort** - 使用 NAT 在集群中每个选定 Node 的相同端口上公开 Service 。
  使用 `NodeIP:NodePort` 从集群外部访问 Service。这是 ClusterIP 的超集。

* **LoadBalancer** - 在当前云中创建一个外部负载均衡器（如果支持的话），
  并为 Service 分配一个固定的外部 IP。这是 NodePort 的超集。

* **ExternalName** - 将 Service 映射到 `externalName`
  字段的内容（例如 `foo.bar.example.com`），
  通过返回带有该名称的 `CNAME` 记录实现。不设置任何类型的代理。

关于不同 Service 类型的更多信息可以在[使用源 IP](/zh-cn/docs/tutorials/services/source-ip/)
教程找到。也请参阅[使用 Service 连接到应用](/zh-cn/docs/tutorials/services/connect-applications-service/)。

另外，需要注意的是有一些 Service 的用例不需要在 spec 中定义 `selector`。
一个创建时未设置 `selector` 的 Service 也不会创建相应的 Endpoints 对象。
这允许用户手动将 Service 映射到特定的端点。
没有 `selector` 的另一种可能是你在严格使用 `type: ExternalName` Service。

## Service 和标签   {#services-and-labels}

Service 为一组 Pod 提供流量路由。Service 是一种抽象，
使得 Kubernetes 中的 Pod 死亡和复制不会影响应用。
在依赖的 Pod（如应用中的前端和后端组件）之间进行发现和路由是由
Kubernetes Service 处理的。

Service 通过[标签和选择算符](/zh-cn/docs/concepts/overview/working-with-objects/labels)来匹配一组 Pod。
标签和选择算符是允许对 Kubernetes 中的对象进行逻辑操作的一种分组原语。
标签是附加在对象上的键/值对，可以以多种方式使用：

* 指定用于开发、测试和生产的对象
* 嵌入版本标记
* 使用标记将对象分类

标签可以在对象创建时或之后附加到对象上，它们可以随时被修改。
现在使用 Service 发布我们的应用并添加一些标签。

### 第一步：创建新 Service   {#step1-creating-a-new-service}

让我们来验证我们的应用正在运行。我们将使用 `kubectl get`
命令并查找现有的 Pod：

```shell
kubectl get pods
```

如果没有 Pod 正在运行，则意味着之前教程中的对象已被清理。这时，
请返回并参考[使用 kubectl 创建 Deployment](/zh-cn/docs/tutorials/kubernetes-basics/deploy-app/deploy-intro#deploy-an-app)
教程重新创建 Deployment。
请等待几秒钟，然后再次列举 Pod。一旦看到一个 Pod 正在运行，你就可以继续了。

接下来，让我们列举当前集群中的 Service：

```shell
kubectl get services
```

为了将 Deployment 公开给外部流量，我们将使用 `kubectl expose` 命令和
`--type=NodePort` 选项：

```shell
kubectl expose deployment/kubernetes-bootcamp --type="NodePort" --port 8080
```

我们现在有一个运行中的 Service 名为 kubernetes-bootcamp。
这里我们看到 Service 收到了一个唯一的集群内 IP（Cluster-IP）、一个内部端口和一个外部 IP
（External-IP）（Node 的 IP）。

要得到外部打开的端口号（对于 `type: NodePort` 的 Service），
我们需要运行 `describe service` 子命令：

```shell
kubectl describe services/kubernetes-bootcamp
```

创建一个名为 `NODE_PORT` 的环境变量，它的值为所分配的 Node 端口：

```shell
export NODE_PORT="$(kubectl get services/kubernetes-bootcamp -o go-template='{{(index .spec.ports 0).nodePort}}')"
echo "NODE_PORT=$NODE_PORT"
```

现在我们可以使用 `curl`、Node 的 IP 地址和对外公开的端口，
来测试应用是否已经被公开到了集群外部：

```shell
curl http://"$(minikube ip):$NODE_PORT"
```

如果你正在使用 Docker Desktop 作为容器驱动来运行 minikube，需要使用
Minikube 隧道。这是因为 Docker Desktop 内部的容器和宿主机是隔离的。

在另一个终端窗口中，执行：

```shell
minikube service kubernetes-bootcamp --url
```

输出结果如下：

```
http://127.0.0.1:51082
!  Because you are using a Docker driver on darwin, the terminal needs to be open to run it.
```

然后使用提供的 URL 访问应用：

```shell
curl 127.0.0.1:51082
```

然后我们就会收到服务器的响应。Service 已经被公开出来。

### 第二步：使用标签   {#step2-using-labels}

Deployment 自动给我们的 Pod 创建了一个标签。通过 `describe deployment`
子命令你可以看到那个标签的名称（对应 `key`）：

```shell
kubectl describe deployment
```

让我们使用这个标签来查询 Pod 列表。我们将使用 `kubectl get pods`
命令和 `-l` 参数，后面给出标签值：

```shell
kubectl get pods -l app=kubernetes-bootcamp
```

你可以用同样的方法列出现有的 Service：

```shell
kubectl get services -l app=kubernetes-bootcamp
```

获取 Pod 的名称，然后存放到 `POD_NAME` 环境变量：

```shell
export POD_NAME="$(kubectl get pods -o go-template --template '{{range .items}}{{.metadata.name}}{{"\n"}}{{end}}')"
echo "Name of the Pod: $POD_NAME"
```

要应用一个新的标签，我们使用 `label` 子命令，
接着是对象类型、对象名称和新的标签：

```shell
kubectl label pods "$POD_NAME" version=v1
```

这将会在我们的 Pod 上应用一个新标签（我们把应用版本锁定到 Pod 上），
然后我们可以通过 `describe pods` 命令检查它：

```shell
kubectl describe pods "$POD_NAME"
```

我们可以看到现在标签已经被附加到我们的 Pod 上。
我们可以通过新的标签来查询 Pod 列表：

```shell
kubectl get pods -l version=v1
```

我们看到了对应的 Pod。

### 第三步：删除一个 Service   {#step3-deleting-a-service}

要删除一个 Service 你可以使用 `delete service` 子命令。这里也可以使用标签：

```shell
kubectl delete service -l app=kubernetes-bootcamp
```

确认对应的 Service 已经消失：

```shell
kubectl get services
```

这里确认了我们的 Service 已经被删除。要确认路由已经不再被公开，
你可以 `curl` 之前公开的 IP 和端口：

```shell
curl http://"$(minikube ip):$NODE_PORT"
```

这证明了集群外部已经不再可以访问应用。
你可以通过在 Pod 内部运行 `curl` 确认应用仍在运行：

```shell
kubectl exec -ti $POD_NAME -- curl http://localhost:8080
```

这里我们看到应用是运行状态。这是因为 Deployment 正在管理应用。
要关闭应用，你还需要删除 Deployment。

##

* [运行应用的多个实例](/zh-cn/docs/tutorials/kubernetes-basics/scale/scale-intro/)的教程。
* 进一步了解 [Service](/zh-cn/docs/concepts/services-networking/service/)。
