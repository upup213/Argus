> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-reset-phase.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`kubeadm reset phase` 使你能够调用 `reset` 过程的基本原子步骤。
因此，如果希望执行自定义操作，你可以让 kubeadm 做一些工作，然后由用户来补足剩余操作。

`kubeadm reset phase` 与
[kubeadm reset 工作流程](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-reset/#reset-workflow)一致，
后台都使用相同的代码。

## kubeadm reset phase {#cmd-reset-phase}

## kubeadm reset phase preflight {#cmd-reset-phase-preflight}

使用此阶段，你可以在要重置的节点上执行启动前检查阶段。

## kubeadm reset phase remove-etcd-member {#cmd-reset-phase-remove-etcd-member}

使用此阶段，你可以从 etcd 集群中移除此控制平面节点的 etcd 成员。

## kubeadm reset phase cleanup-node {#cmd-reset-phase-cleanup-node}

使用此阶段，你可以在此节点上执行清理工作。

##

* [kubeadm init](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init/)
  引导 Kubernetes 控制平面节点
* [kubeadm join](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join/)
  将节点添加到集群
* [kubeadm reset](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-reset/)
  恢复通过 `kubeadm init` 或 `kubeadm join` 操作对主机所做的任何更改
* [kubeadm alpha](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-alpha/)
  尝试实验性功能
