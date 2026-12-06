> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/glossary/resourceclaimtemplate.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

定义一个模板，Kubernetes 可据此创建
。ResourceClaimTemplate
用于在[动态资源分配（DRA）](/zh-cn/docs/concepts/resource-management/dynamic-resource-allocation/)中为每个
 提供对一些独立、相似的资源的访问权限。

当工作负载规约中引用了 ResourceClaimTemplate 时，
Kubernetes 会基于模板自动创建 ResourceClaim 对象。
每个 ResourceClaim 都会绑定到一个特定的 Pod 或 PodGroup。
当 Pod 终止或 PodGroup 被删除时，Kubernetes 会删除相应的 ResourceClaim。
PodGroup ResourceClaimTemplate 要求启用
[`DRAWorkloadResourceClaims`](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/#DRAWorkloadResourceClaims)
特性。
