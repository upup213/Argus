> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/network/reconfigure-default-service-ip-ranges.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本文介绍如何重新配置集群中分配的默认 Service IP 范围。

##

## 重新配置 Kubernetes 默认 ServiceCIDR   {#kubernetes-default-service-cidr-reconfiguration}

本文解释了如何管理 Kubernetes 集群中的 Service IP 地址范围，这也会影响集群针对不同 Service 所支持的 IP 协议族。

可用于 Service ClusterIP 的 IP 协议族由传递给 kube-apiserver 的 `--service-cluster-ip-range`
参数决定。要更好地了解 Service IP 地址分配，请参考
[Service IP 地址分配追踪](/zh-cn/docs/reference/networking/virtual-ips/#ip-address-objects)文档。

自 Kubernetes 1.33 起，为集群所配置的 Service IP 协议族会通过名为 `kubernetes` 的 ServiceCIDR 对象反映。
Kubernetes 的 ServiceCIDR 由第一个启动的 kube-apiserver 实例根据其 `--service-cluster-ip-range`
参数配置创建。为了确保集群行为一致，所有 kube-apiserver 实例必须使用相同的
`--service-cluster-ip-range` 配置，其取值需与默认的 kubernetes ServiceCIDR 对象保持一致。

### Kubernetes ServiceCIDR 重新配置类别   {#kubernetes-service-cidr-reconfiguration-categories}

我们可以将 ServiceCIDR 的重新配置分为以下几种情形：

* **扩展现有的 ServiceCIDR：**
  这可以通过添加新的 ServiceCIDR 对象动态完成，无需重新配置 kube-apiserver。
  请参考[扩展 Service IP 范围](/zh-cn/docs/tasks/network/extend-service-ip-ranges/)的专门文档。

* **保留主 ServiceCIDR 的单栈到双栈转换：**
  这意味着引入次要 IP 协议族（IPv6 到仅 IPv4 集群，或 IPv4 到仅 IPv6 集群），
  同时保留原 IP 协议族作为主协议族。
  这需要更新 kube-apiserver 配置，并相应修改需要处理这个附加 IP 协议族的各个集群组件。
  这些组件包括但不限于 kube-proxy、CNI 或网络插件、服务网格实现和 DNS 服务。

* **保留主 ServiceCIDR 的双栈到单栈转换：**
  这意味着从双栈集群中移除次要 IP 协议族，恢复为单一 IP 协议族，同时保留原主 IP 协议族。
  除了重新配置这些组件以匹配新的 IP 协议族外，你还可能需要处理那些显式使用被移除
  IP 协议族的 Service。

* **变更主 ServiceCIDR 的任何情形：**
  完全替换默认 ServiceCIDR 是一项复杂的操作。如果新旧 ServiceCIDR 不重叠，
  [则需要重新编号所有现有 Service 并更改 `kubernetes.default` Service](#illustrative-reconfiguration-steps)。
  如果主 IP 协议族也发生变化，则更为复杂，可能需要修改多个集群组件（如 kubelet、网络插件等）
  以匹配新的主 IP 协议族。

### 替换默认 ServiceCIDR 的手动操作   {#manual-operations-for-replacing-the-default-service-cidr}

重新配置默认 ServiceCIDR 需要集群运维人员、管理员或管理集群生命周期的软件执行一系列手动步骤。
这些通常包括：

1. **更新** kube-apiserver 配置：
   使用新的 IP 范围修改 `--service-cluster-ip-range` 参数。

2. **重新配置**网络组件：这一步至关重要，具体步骤取决于正在使用的联网组件。
   这可能包括更新配置文件、重启代理 Pod，或更新组件以处理新的 ServiceCIDR 和期望的 Pod IP 协议族配置。
   典型组件可以是 Kubernetes Service（例如 kube-proxy）的实现、
   所配置的网络插件以及服务网格控制器和 DNS 服务器等潜在的其他联网组件，
   以确保它们能够正确处理流量并使用新的 IP 协议族配置来执行服务发现。

3. **管理现有 Service：**
   如果某些 Service 所使用的 IP 不在新配置的范围内，则需处理这些服务。
   你可以选择重新创建（会造成停机并重新分配 IP），或者采取更复杂的重新配置策略。
4. **重新创建 Kubernetes 内部服务：**
   如果主 IP 协议族发生变化，或者被替换为另一个不同的网络，
   则必须删除并重新创建 `kubernetes.default` Service，以便从新的 Service CIDR 获取 IP 地址。

### 示例重新配置步骤   {#illustrative-reconfiguration-steps}

以下步骤描述了受控的重新配置过程，重点是完全替换默认 ServiceCIDR 并重新创建 `kubernetes.default` Service：

1. 使用初始的 `--service-cluster-ip-range` 启动 kube-apiserver。
2. 创建初始 Service，使其从该范围获取 IP。
3. 引入新的 ServiceCIDR，作为重新配置的临时目标。
4. 将默认的 `kubernetes` ServiceCIDR 标记为删除（由于存在 IP 和 Finalizer，会处于 Pending 状态）。
   这将阻止从旧的范围分配新的 IP。

5. 重新创建现有 Service。这些 Service 应从新的临时 ServiceCIDR 分配 IP。
6. 使用配置的新 ServiceCIDR 重新启动 kube-apiserver，并关闭旧实例。
7. 删除 `kubernetes.default` Service。新的 kube-apiserver 将在新的
   ServiceCIDR 范围内重新创建此 Service。

##

* [Kubernetes 联网概念](/zh-cn/docs/concepts/cluster-administration/networking/)
* [Kubernetes 双栈服务](/zh-cn/docs/concepts/services-networking/dual-stack/)
* [扩展 Kubernetes Service IP 范围](/zh-cn/docs/tasks/network/extend-service-ip-ranges/)
