> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/tasks/administer-cluster/kubeadm/upgrading-linux-nodes.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

本页讲述了如何升级用 kubeadm 创建的 Linux 工作节点。

##

* 你自己要熟悉[升级剩余 kubeadm 集群的过程](/zh-cn/docs/tasks/administer-cluster/kubeadm/kubeadm-upgrade)。
  你需要先升级控制面节点，再升级 Linux 工作节点。

## 更改软件包仓库   {#changing-the-package-repository}

如果你正在使用社区自治的软件包仓库（`pkgs.k8s.io`），
你需要启用所需的 Kubernetes 小版本的软件包仓库。
这一点在[更改 Kubernetes 软件包仓库](/zh-cn/docs/tasks/administer-cluster/kubeadm/change-package-repository/)文档中有详细说明。

## 升级工作节点   {#upgrading-worker-nodes}

### 升级 kubeadm 和 kubectl   {#upgrade-kubeadm-and-kubectl}

升级 kubeadm 和 kubectl：

根据[版本偏差策略](/zh-cn/releases/version-skew-policy/#kubectl)，kubectl
与 kube-apiserver 的版本偏差必须在一个次要版本以内。

如果你在升级工作节点之前需要跨多个次要版本升级控制平面，那么节点本地的
kubectl 可能会超出允许的版本偏差范围。此处将 kubectl 与 kubeadm
一同升级，可确保在整个节点升级过程中，它始终处于受支持的版本范围内。

```shell
# 将 .x-* 中的 x 替换为最新的补丁版本
sudo apt-mark unhold kubeadm kubectl && \
sudo apt-get update && sudo apt-get install -y kubeadm='.x-*' kubectl='.x-*' && \
sudo apt-mark hold kubeadm kubectl
```

对于使用 DNF4 的系统（Fedora < 41、RHEL/CentOS < 10）：

```shell
# 将 .x-* 中的 x 替换为最新的补丁版本
sudo dnf install -y kubeadm-'.x-*' kubectl-'.x-*' --disableexcludes=kubernetes
```

对于使用 DNF5 的系统：

```shell
# 将 .x-* 中的 x 替换为最新的补丁版本
sudo dnf install -y kubeadm-'.x-*' kubectl-'.x-*' --setopt=disable_excludes=kubernetes
```

### 执行 "kubeadm upgrade"    {#call-kubeadm-upgrade}

对于工作节点，下面的命令会升级本地的 kubelet 配置：

```shell
sudo kubeadm upgrade node
```

### 腾空节点   {#drain-node}

将节点标记为不可调度并驱逐所有负载，准备节点的维护：

```shell

# 在控制平面节点上执行此命令
# 将 <node-to-drain> 替换为你正腾空的节点的名称
kubectl drain <node-to-drain> --ignore-daemonsets
```

### 升级 kubelet   {#upgrade-kubelet}

1. 升级 kubelet:

   ```shell
   # 将 .x-* 中的 x 替换为最新的补丁版本
   sudo apt-mark unhold kubelet kubectl && \
   sudo apt-get update && sudo apt-get install -y kubelet='.x-*' kubectl='.x-*' && \
   sudo apt-mark hold kubelet kubectl
   ```

   对于使用 DNF4 的系统（Fedora < 41、RHEL/CentOS < 10）：

   ```shell
   # 将 .x-* 中的 x 替换为最新的补丁版本
   sudo dnf install -y kubelet-'.x-*' --disableexcludes=kubernetes
   ```

   对于使用 DNF5 的系统：

   ```shell
   # 将 .x-* 中的 x 替换为最新的补丁版本
   sudo dnf install -y kubelet-'.x-*' --setopt=disable_excludes=kubernetes
   ```

2. 重启 kubelet：

   ```shell
   sudo systemctl daemon-reload
   sudo systemctl restart kubelet
   ```

### 取消对节点的保护   {#uncordon-node}

通过将节点标记为可调度，让节点重新上线：

```shell
# 在控制平面节点上执行此命令
# 将 <node-to-uncordon> 替换为你的节点名称
kubectl uncordon <node-to-uncordon>
```

##

* 查阅如何[升级 Windows 节点](/zh-cn/docs/tasks/administer-cluster/kubeadm/upgrading-windows-nodes/)。
