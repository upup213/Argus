> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/command-line-tools-reference/feature-gates/ResourceHealthStatus.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

在 Pod 的 `.status` 中启用 `allocatedResourcesStatus` 字段。
此字段报告 Pod 中每个容器的额外细节，包括分配给 Pod 的每个设备的健康信息。

从 v1.36（Beta 版）开始，健康报告包含一个可选的“消息”字段，
提供有关健康状态的更多人类可读的上下文，例如错误详情或故障原因。

此特性适用于同时由[设备插件](/zh-cn/docs/concepts/extend-kubernetes/compute-storage-net/device-plugins/#device-plugin-and-unhealthy-devices)和[动态资源分配（DRA）](/zh-cn/docs/concepts/scheduling-eviction/dynamic-resource-allocation/#device-health-monitoring)
所管理的设备。有关更多细节，
请参见[设备插件与不健康设备](/zh-cn/docs/concepts/extend-kubernetes/compute-storage-net/device-plugins/#device-plugin-and-unhealthy-devices)。
