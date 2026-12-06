> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/configure-pod-container/assign-pods-nodes.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

此页面显示如何将 Kubernetes Pod 指派给 Kubernetes 集群中的特定节点。

##

## 给节点添加标签  {#add-a-label-to-a-node}

1. 列出你的集群中的，
   包括这些节点上的标签：

   ```shell
   kubectl get nodes --show-labels
   ```

   输出类似如下：

   ```shell
   NAME      STATUS    ROLES    AGE     VERSION        LABELS
   worker0   Ready     <none>   1d      v1.13.0        ...,kubernetes.io/hostname=worker0
   worker1   Ready     <none>   1d      v1.13.0        ...,kubernetes.io/hostname=worker1
   worker2   Ready     <none>   1d      v1.13.0        ...,kubernetes.io/hostname=worker2
   ```

2. 从你的节点中选择一个，为它添加标签：

   ```shell
   kubectl label nodes <your-node-name> disktype=ssd
   ```

   `<your-node-name>` 是你选择的节点的名称。

3. 验证你选择的节点确实带有 `disktype=ssd` 标签：

   ```shell
   kubectl get nodes --show-labels
   ```

   输出类似如下：

   ```shell
   NAME      STATUS    ROLES    AGE     VERSION        LABELS
   worker0   Ready     <none>   1d      v1.13.0        ...,disktype=ssd,kubernetes.io/hostname=worker0
   worker1   Ready     <none>   1d      v1.13.0        ...,kubernetes.io/hostname=worker1
   worker2   Ready     <none>   1d      v1.13.0        ...,kubernetes.io/hostname=worker2
   ```

   在前面的输出中，你可以看到 `worker0` 节点有 `disktype=ssd` 标签。

## 创建一个将被调度到你选择的节点的 Pod  {#create-a-pod-scheduled-to-chosen-node}

此 Pod 配置文件描述了一个拥有节点选择器 `disktype: ssd` 的 Pod。这表明该 Pod
将被调度到有 `disktype=ssd` 标签的节点。

1. 使用该配置文件创建一个 Pod，该 Pod 将被调度到你选择的节点上：

   ```shell
   kubectl create -f https://k8s.io/examples/pods/pod-nginx.yaml
   ```

2. 验证 Pod 确实运行在你选择的节点上：

   ```shell
   kubectl get pods --output=wide
   ```

   输出类似如下：

   ```shell
   NAME     READY     STATUS    RESTARTS   AGE    IP           NODE
   nginx    1/1       Running   0          13s    10.200.0.4   worker0
   ```

## 创建一个会被调度到特定节点上的 Pod  {#create-a-pod-scheduled-to-specific-node}

你也可以通过设置 `nodeName` 将某个 Pod 调度到特定的节点。

使用此配置文件来创建一个 Pod，该 Pod 将只能被调度到 `foo-node` 节点。

##

* 进一步了解[标签和选择算符](/zh-cn/docs/concepts/overview/working-with-objects/labels/)
* 进一步了解[节点](/zh-cn/docs/concepts/architecture/nodes/)
