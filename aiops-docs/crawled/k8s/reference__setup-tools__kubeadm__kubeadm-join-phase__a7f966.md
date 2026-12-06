> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join-phase.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`kubeadm join phase` 使你能够调用 `join` 过程的基本原子步骤。
因此，如果希望执行自定义操作，可以让 kubeadm 做一些工作，然后由用户来补足剩余操作。

`kubeadm join phase` 与
[kubeadm join 工作流程](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join/#join-workflow)一致，
后台都使用相同的代码。

## kubeadm join phase {#cmd-join-phase}

## kubeadm join phase preflight {#cmd-join-phase-preflight}

使用此命令可以在即将加入集群的节点上执行启动前检查。

## kubeadm join phase control-plane-prepare {#cmd-join-phase-control-plane-prepare}

使用此阶段，你可以准备一个作为控制平面的节点。

## kubeadm join phase kubelet-start {#cmd-join-phase-kubelet-start}

使用此阶段，你可以配置 kubelet 设置、证书和（重新）启动 kubelet。

## kubeadm join phase etcd-join {#cmd-join-phase-etcd-join}

将新的 etcd 成员加入 etcd 集群。

## kubeadm join phase control-plane-join {#cmd-join-phase-control-plane-join}

使用此阶段，你可以将节点作为控制平面实例加入。

## kubeadm join phase wait-control-plane {#cmd-join-wait-control-plane}

等待控制平面组件启动。

##

* [kubeadm init](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init/)
  引导 Kubernetes 控制平面节点。
* [kubeadm join](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join/)
  将节点添加到集群。
* [kubeadm reset](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-reset/)
  恢复通过 `kubeadm init` 或 `kubeadm join` 操作对主机所做的任何更改。
* [kubeadm alpha](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-alpha/)
  尝试实验性功能。
