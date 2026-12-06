> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/concepts/storage/storage-limits.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

此页面描述了各个云供应商可挂接至一个节点的最大卷数。

谷歌、亚马逊和微软等云供应商通常对可以挂接到节点的卷数量进行限制。
Kubernetes 需要尊重这些限制。否则，在节点上调度的 Pod 可能会卡住去等待卷的挂接。

## Kubernetes 的默认限制   {#kubernetes-default-limits}

Kubernetes 调度器对挂接到一个节点的卷数有默认限制：

<table>
  <tr><th>云服务</th><th>每节点最大卷数</th></tr>
  <tr><td><a href="https://aws.amazon.com/ebs/">Amazon Elastic Block Store (EBS)</a></td><td>39</td></tr>
  <tr><td><a href="https://cloud.google.com/persistent-disk/">Google Persistent Disk</a></td><td>16</td></tr>
  <tr><td><a href="https://azure.microsoft.com/en-us/services/storage/main-disks/">Microsoft Azure Disk Storage</a></td><td>16</td></tr>
</table>

## 动态卷限制   {#dynamic-volume-limits}

以下卷类型支持动态卷限制。

- Amazon EBS
- Google Persistent Disk
- Azure Disk
- CSI

对于由树内插件管理的卷，Kubernetes 会自动确定节点类型并确保节点上可挂接的卷数目合规。例如：

* 在 <a href="https://cloud.google.com/compute/">Google Compute Engine</a> 环境中，
  [根据节点类型](https://cloud.google.com/compute/docs/disks/#pdnumberlimits)最多可以将
  127 个卷挂接到节点。

* 对于 M5、C5、R5、T3 和 Z1D 实例类型的 Amazon EBS 磁盘，Kubernetes 仅允许 25 个卷挂接到节点。
  对于 <a href="https://aws.amazon.com/ec2/">Amazon Elastic Compute Cloud (EC2)</a>
  上的其他实例类型，Kubernetes 允许 39 个卷挂接至节点。

* 在 Azure 环境中，根据节点类型，最多 64 个磁盘可以挂接至一个节点。
  更多详细信息，请参阅
  [Azure 虚拟机的数量大小](https://docs.microsoft.com/zh-cn/azure/virtual-machines/windows/sizes)。

* 如果 CSI 存储驱动（使用 `NodeGetInfo`）为节点通告卷数上限，则

  将遵守该限制值。参考
  [CSI 规范](https://github.com/container-storage-interface/spec/blob/master/spec.md#nodegetinfo)获取更多详细信息。

* 对于由已迁移到 CSI 驱动的树内插件管理的卷，最大卷数将是 CSI 驱动报告的卷数。

### 可变的 CSI 节点可分配数   {#mutable-csi-node-allocatable-count}

CSI 驱动可以在运行时动态调整可以挂载到 Node 的最大卷数量。
这提高了调度准确性，并减少了由于资源可用性变化导致的 Pod 调度失败。

要使用此特性，你必须在以下组件上启用 `MutableCSINodeAllocatableCount`
特性门控：

- `kube-apiserver`
- `kubelet`

#### 定期更新

当启用时，CSI 驱动可以通过在 `CSIDriver` 规约中设置
`nodeAllocatableUpdatePeriodSeconds` 字段来请求定期更新其卷限制。
例如：

```yaml
apiVersion: storage.k8s.io/v1
kind: CSIDriver
metadata:
  name: hostpath.csi.k8s.io
spec:
  nodeAllocatableUpdatePeriodSeconds: 60
```

kubelet 将使用 `nodeAllocatableUpdatePeriodSeconds`
中指定的时间间隔，定期调用相应的 CSI 驱动的 `NodeGetInfo`
端点来刷新可挂接卷的最大数量。此字段允许的最小值为 10 秒。

如果卷挂载操作失败并返回 `ResourceExhausted` 错误（gRPC 代码 8），
Kubernetes 会立即触发对此节点可分配卷数量的更新。此外，kubelet
会将受影响的 Pod 标记为 Failed，从而使它们的控制器处理重新创建。
这防止了 Pod 无限期地停留在 `ContainerCreating` 状态。

### 防止在未安装 CSI 驱动程序的情况下放置 Pod

`VolumeLimitScaling`
[特性门控](/zh-cn/docs/reference/command-line-tools-reference/feature-gates#VolumeLimitScaling)在
Kubernetes v1.37 中默认启用。

然而，要在缺少 CSI 驱动的节点上阻止 Pod 调度，需要通过 `CSIDriver` 对象的
`spec.preventPodSchedulingIfMissing` 字段显式启用。

`preventPodSchedulingIfMissing` 字段默认为 `false`，如果你不希望 Pod 被调度到缺少 CSI 驱动的节点上，
必须将其设置为 `true`。之所以默认设为 `false`，是出于向后兼容的考虑，同时也是为了兼容
[Cluster Autoscaler](https://github.com/kubernetes/autoscaler/tree/master/cluster-autoscaler)，
因为后者在自动扩缩阶段可能无法感知 CSI 卷的限制（见下文相应章节）。

```yaml
apiVersion: storage.k8s.io/v1
kind: CSIDriver
metadata:
  name: hostpath.csi.k8s.io
spec:
  preventPodSchedulingIfMissing: true
```

### CSI 卷附加限制和集群自动扩缩器

当传入 `--enable-csi-node-aware-scheduling=true` 参数时，
[Cluster Autoscaler](https://github.com/kubernetes/autoscaler/tree/master/cluster-autoscaler)
可以将 CSI 卷限制纳入考量。此选项与 `VolumeLimitScaling` 特性门控相互独立。

如果你使用 Cluster Autoscaler，只有当 Cluster Autoscaler 配置了
`--enable-csi-node-aware-scheduling=true` 时，才可以将 `spec.preventPodSchedulingIfMissing`
设置为 `true`。否则，其调度模拟不会包含新节点所需的 `CSINode` 信息，Cluster Autoscaler
可能无法为使用 CSI 卷的 Pending Pod 完成扩容。
