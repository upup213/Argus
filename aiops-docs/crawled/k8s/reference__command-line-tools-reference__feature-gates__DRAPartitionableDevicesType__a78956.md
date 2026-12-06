> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/command-line-tools-reference/feature-gates/DRAPartitionableDevicesType.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

启用 ResourceSlice 上的 `PartitionTypeAttribute` 字段，
该字段使[可分区](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/dra-features/#partitionable-devices)资源池进入
[ResourcePoolStatusRequest](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/dra-observability/#resource-pool-partition-summary)
的类型化分区摘要视图。该字段指定一个设备属性（例如 MIG 配置），其值用于对每个分区类型分组，
从而让 ResourcePoolStatusRequest 能够报告每个分区类型还有多少设备可以分配。此特性建立在
[`DRAPartitionableDevices`](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/#DRAPartitionableDevices)
和
[`DRAResourcePoolStatus`](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/#DRAResourcePoolStatus)
特性门控之上，这两个门控也必须一并启用。
