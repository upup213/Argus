> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/glossary/api-eviction.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

API 发起的驱逐是一个先调用
[Eviction API](/docs/reference/generated/kubernetes-api//#create-eviction-pod-v1-core)
创建 `Eviction` 对象，再由该对象体面地中止 Pod 的过程。

你可以通过 kube-apiserver 的客户端，比如 `kubectl drain` 这样的命令，直接调用 Eviction API 发起驱逐。
当 `Eviction` 对象创建出来之后，该对象将驱动 API 服务器终止选定的 Pod。

API 发起的驱逐取决于你配置的 [`PodDisruptionBudgets`](/zh-cn/docs/tasks/run-application/configure-pdb/)
和 [`terminationGracePeriodSeconds`](/zh-cn/docs/concepts/workloads/pods/pod-lifecycle#pod-termination)。

API 发起的驱逐不同于[节点压力引发的驱逐](/zh-cn/docs/concepts/scheduling-eviction/node-pressure-eviction/)。

* 有关详细信息，请参阅 [API 发起的驱逐](/zh-cn/docs/concepts/scheduling-eviction/api-eviction/)。
