> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/node/node-labels.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

Kubernetes 预先填充了一组标准
。

你还可以通过 kubelet 配置或使用 Kubernetes API 在节点上设置自己的标签。

## 预设标签 {#preset-labels}

Kubernetes 在节点上设置的预设标签有：

* [`kubernetes.io/arch`](/zh-cn/docs/reference/labels-annotations-taints/#kubernetes-io-arch)
* [`kubernetes.io/hostname`](/zh-cn/docs/reference/labels-annotations-taints/#kubernetesiohostname)
* [`kubernetes.io/os`](/zh-cn/docs/reference/labels-annotations-taints/#kubernetes-io-os)
* [`node.kubernetes.io/instance-type`](/zh-cn/docs/reference/labels-annotations-taints/#nodekubernetesioinstance-type)
  （如果 kubelet 知道此信息 &ndash; Kubernetes 可能没有这些信息来设置标签）
* [`topology.kubernetes.io/region`](/zh-cn/docs/reference/labels-annotations-taints/#topologykubernetesioregion)
  （如果 kubelet 知道此信息 &ndash; Kubernetes 可能没有这些信息来设置标签）
* [`topology.kubernetes.io/zone`](/zh-cn/docs/reference/labels-annotations-taints/#topologykubernetesiozone)
  （如果 kubelet 知道此信息 &ndash; Kubernetes 可能没有这些信息来设置标签）

这些标签的值是特定于云提供商的，并且不保证其可靠性。
例如，`kubernetes.io/hostname` 的值在某些环境中可能与节点名称相同，
而在其他环境中可能与节点名称不同。

##

- 有关常见标签的列表，请参阅[众所周知的标签、注释和污点](/zh-cn/docs/reference/labels-annotations-taints/)。
- 了解如何[向节点添加标签](/zh-cn/docs/tasks/configure-pod-container/assign-pods-nodes/#add-a-label-to-a-node)。
