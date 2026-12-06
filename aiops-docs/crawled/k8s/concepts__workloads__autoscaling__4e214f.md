> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/concepts/workloads/autoscaling.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

在 Kubernetes 中，你可以根据当前的资源需求**扩缩**工作负载。
这让你的集群可以更灵活、更高效地面对资源需求的变化。

当你扩缩工作负载时，你可以增加或减少工作负载所管理的副本数量，或者就地调整副本的可用资源。

第一种手段称为**水平扩缩**，第二种称为**垂直扩缩**。

扩缩工作负载有手动和自动两种方式，这取决于你的使用情况。

## 手动扩缩工作负载   {#scaling-workloads-manually}

Kubernetes 支持工作负载的手动扩缩。水平扩缩可以使用 `kubectl` 命令行工具完成。
对于垂直扩缩，你需要**更新**工作负载的资源定义。

这两种策略的示例见下文。

- **水平扩缩**：[运行应用程序的多个实例](/zh-cn/docs/tutorials/kubernetes-basics/scale/scale-intro/)
- **垂直扩缩**：[调整分配给容器的 CPU 和内存资源](/zh-cn/docs/tasks/configure-pod-container/resize-container-resources)

## 自动扩缩工作负载   {#scaling-workloads-automatically}

Kubernetes 也支持工作负载的**自动扩缩**，这也是本页的重点。

在 Kubernetes 中**自动扩缩**的概念是指自动更新管理一组 Pod 的能力（例如
）。

### 水平扩缩工作负载   {#scaling-workloads-horizontally}

在 Kubernetes 中，你可以使用
[HorizontalPodAutoscaler](/zh-cn/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/)（HPA）
实现工作负载的自动水平扩缩。

它以 Kubernetes API 资源和的方式实现，
并定期调整工作负载中的数量以满足设置的资源利用率，如
CPU 或内存利用率。

这是一个为 Deployment 部署配置 HorizontalPodAutoscaler
的[示例教程](/zh-cn/docs/tasks/run-application/horizontal-pod-autoscale-walkthrough)。

### 垂直扩缩工作负载   {#scaling-workloads-vertically}

你可以使用
[VerticalPodAutoscaler](/zh-cn/docs/concepts/workloads/autoscaling/vertical-pod-autoscale/)（VPA）
实现工作负载的垂直扩缩。
不同于 HPA，VPA 并非默认包含于 Kubernetes，而是一个附加组件，
你或集群管理员可能需要在使用它之前部署该组件。

安装后，你可以为工作负载创建  (CRD)，
定义**如何**以及**何时**扩缩被管理副本的资源。

你需要在集群中安装 [Metrics Server](https://github.com/kubernetes-sigs/metrics-server)，这样，你的 VPA 才能正常工作。

#### 就地 Pod 垂直扩缩容   {#in-place-pod-vertical-scaling}

截至 Kubernetes ，VPA（垂直 Pod 自动伸缩）尚不支持就地调整 Pod 大小，但该集成正在开发中。
如需手动进行就地扩缩容，请参阅[就地调整容器资源](/zh-cn/docs/tasks/configure-pod-container/resize-container-resources/)。

### 根据集群规模自动扩缩   {#autoscaling-based-on-cluster-size}

对于需要根据集群规模实现扩缩的工作负载（例如：`cluster-dns` 或者其他系统组件），
你可以使用 [Cluster Proportional Autoscaler](https://github.com/kubernetes-sigs/cluster-proportional-autoscaler)。
与 VPA 一样，这个项目不是 Kubernetes 核心项目的一部分，它在 GitHub 上有自己的项目。

集群弹性伸缩器（Cluster Proportional Autoscaler）会观测可调度和处理器核数量，
并调整目标工作负载的副本数量。

如果副本的数量需要保持一致，
你可以使用 [Cluster Proportional Vertical Autoscaler](https://github.com/kubernetes-sigs/cluster-proportional-vertical-autoscaler)
来根据集群规模进行垂直扩缩。
这个项目目前处于 **Beta** 阶段，你可以在 GitHub 上找到它。

集群弹性伸缩器（Cluster Proportional Autoscaler）通过调整工作负载副本数量实现扩缩容，
而垂直集群弹性伸缩器 (Cluster Proportional Vertical Autoscaler) 则根据集群中的节点数和/或 CPU 核数，
调整工作负载（例如 Deployment 或 DaemonSet）的资源请求值。

### 事件驱动型自动扩缩   {#event-driven-autoscaling}

通过事件驱动实现工作负载的扩缩也是可行的，
例如使用 [Kubernetes Event Driven Autoscaler (**KEDA**)](https://keda.sh/)。

KEDA 是 CNCF 的毕业项目，能让你根据要处理事件的数量对工作负载进行扩缩，例如队列中消息的数量。
有多种针对不同事件源的适配可供选择。

### 根据计划自动扩缩   {#autoscaling-based-on-schedules}

扩缩工作负载的另一种策略是**计划**进行扩缩，例如在非高峰时段减少资源消耗。

与事件驱动自动扩缩容类似，
这种行为可以使用 KEDA 和 [`Cron` scaler](https://keda.sh/docs/latest/scalers/cron/) 实现。
`Cron` 扩缩器允许你根据预设的时间表（以及时区）对工作负载进行扩容或缩容。

## 扩缩集群基础设施   {#scaling-cluster-infrastructure}

如果扩缩工作负载无法满足你的需求，你也可以扩缩集群基础设施本身。

扩缩集群基础设施通常是指增加或移除。

阅读[节点自动扩缩](/zh-cn/docs/concepts/cluster-administration/node-autoscaling/)了解更多信息。

##

- 了解有关横向扩缩的更多信息
  - [扩缩 StatefulSet](/zh-cn/docs/tasks/run-application/scale-stateful-set/)
  - [HorizontalPodAutoscaler 演练](/zh-cn/docs/tasks/run-application/horizontal-pod-autoscale-walkthrough/)
- [调整分配给容器的 CPU 和内存资源](/zh-cn/docs/tasks/configure-pod-container/resize-container-resources/)
- [自动扩缩集群 DNS 服务](/zh-cn/docs/tasks/administer-cluster/dns-horizontal-autoscaling/)
- 了解[节点自动扩缩](/zh-cn/docs/concepts/cluster-administration/node-autoscaling/)
