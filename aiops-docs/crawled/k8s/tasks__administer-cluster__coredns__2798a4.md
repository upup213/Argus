> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/administer-cluster/coredns.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

此页面介绍了 CoreDNS 升级过程以及如何安装 CoreDNS。

##

## 关于 CoreDNS

[CoreDNS](https://coredns.io) 是一款灵活可扩展的 DNS 服务器，
也是 Kubernetes 集群 DNS 的默认实现。
与 Kubernetes 一样，CoreDNS 项目由
 托管。

## 安装 CoreDNS

有关手动部署 CoreDNS，请参阅 [CoreDNS 网站](https://coredns.io/manual/installation/)。

## 升级 CoreDNS

你可以在
[Kubernetes 中的 CoreDNS 版本](https://github.com/coredns/deployment/blob/master/kubernetes/CoreDNS-k8s_version.md)页面查看
kubeadm 为不同版本 Kubernetes 所安装的 CoreDNS 版本。

如果你只想升级 CoreDNS 或使用自己的定制镜像，也可以手动升级 CoreDNS。
参考[指南和演练](https://github.com/coredns/deployment/blob/master/kubernetes/Upgrading_CoreDNS.md)
文档了解如何平滑升级 CoreDNS 。
在升级你的集群过程中，请确保保留现有 CoreDNS 的配置（"Corefile"）。

如果使用 `kubeadm` 工具来升级集群，则 `kubeadm` 可以自动处理保留现有 CoreDNS
配置这一事项。

## CoreDNS 调优

当资源利用方面有问题时，优化 CoreDNS 的配置可能是有用的。
有关详细信息，
请参阅有关[扩缩 CoreDNS 的文档](https://github.com/coredns/deployment/blob/master/kubernetes/Scaling_CoreDNS.md)。

##

你可以通过修改 CoreDNS 配置文件（"Corefile"）来配置 [CoreDNS](https://coredns.io)
以支持除基本服务名称解析之外的多种使用场景。
请参考 `kubernetes` CoreDNS 插件的[文档](https://coredns.io/plugins/kubernetes/)
或者 CoreDNS 博客上的博文
[Kubernetes 的自定义 DNS 条目](https://coredns.io/2017/05/08/custom-dns-entries-for-kubernetes/)，
以了解更多信息。
