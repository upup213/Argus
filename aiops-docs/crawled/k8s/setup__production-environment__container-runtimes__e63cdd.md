> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/setup/production-environment/container-runtimes.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

你需要在集群内每个节点上安装一个

以使 Pod 可以运行在上面。本文概述了所涉及的内容并描述了与节点设置相关的任务。

Kubernetes
要求你使用符合（CRI）的运行时。

有关详细信息，请参阅 [CRI 版本支持](#cri-versions)。
本页简要介绍在 Kubernetes 中几个常见的容器运行时的用法。

- [containerd](#containerd)
- [CRI-O](#cri-o)
- [Docker Engine](#docker)
- [Mirantis Container Runtime](#mcr)

v1.24 之前的 Kubernetes 版本直接集成了 Docker Engine 的一个组件，名为 **dockershim**。
这种特殊的直接整合不再是 Kubernetes 的一部分
（这次删除被作为 v1.20 发行版本的一部分[宣布](/zh-cn/blog/2020/12/08/kubernetes-1-20-release-announcement/#dockershim-deprecation)）。

你可以阅读[检查 Dockershim 移除是否会影响你](/zh-cn/docs/tasks/administer-cluster/migrating-from-dockershim/check-if-dockershim-removal-affects-you/)
以了解此删除可能会如何影响你。要了解如何使用 dockershim 进行迁移，
请参阅[从 Dockershim 迁移](/zh-cn/docs/tasks/administer-cluster/migrating-from-dockershim/)。

如果你正在运行 v 以外的 Kubernetes 版本，查看对应版本的文档。

## 安装和配置先决条件  {#install-and-configure-prerequisites}

### 网络配置 {#network-configuration}

默认情况下，Linux 内核不允许 IPv4 数据包在接口之间路由。
大多数 Kubernetes 集群网络实现都会更改此设置（如果需要），但有些人可能希望管理员为他们执行此操作。
（有些人可能还期望设置其他 sysctl 参数、加载内核模块等；请参阅你的特定网络实施的文档。）

### 启用 IPv4 数据包转发   {#prerequisite-ipv4-forwarding-optional}

手动启用 IPv4 数据包转发：

```bash
# 设置所需的 sysctl 参数，参数在重新启动后保持不变
cat <<EOF | sudo tee /etc/sysctl.d/k8s.conf
net.ipv4.ip_forward = 1
EOF

# 应用 sysctl 参数而不重新启动
sudo sysctl --system
```

使用以下命令验证 `net.ipv4.ip_forward` 是否设置为 1：

```bash
sysctl net.ipv4.ip_forward
```

## CGroup 驱动  {#cgroup-drivers}

在 Linux 上，用于限制分配给进程的资源。

 和底层容器运行时都需要对接控制组来强制执行
[为 Pod 和容器管理资源](/zh-cn/docs/concepts/configuration/manage-resources-containers/)
并为诸如 CPU、内存这类资源设置请求和限制。若要对接控制组，kubelet 和容器运行时需要使用一个 **CGroup 驱动**。
关键的一点是 kubelet 和容器运行时需使用相同的 CGroup 驱动并且采用相同的配置。

可用的 CGroup 驱动有两个：

* [`cgroupfs`](#cgroupfs-cgroup-driver)
* [`systemd`](#systemd-cgroup-driver)

### CGroup 驱动 {#cgroupfs-cgroup-driver}

`cgroupfs` 驱动是 [kubelet 中默认的 CGroup 驱动](/zh-cn/docs/reference/config-api/kubelet-config.v1beta1)。
当使用 `cgroupfs` 驱动时， kubelet 和容器运行时将直接对接 CGroup 文件系统来配置 CGroup。

当 [systemd](https://www.freedesktop.org/wiki/Software/systemd/) 是初始化系统时，
**不** 推荐使用 `cgroupfs` 驱动，因为 systemd 期望系统上只有一个 CGroup 管理器。
此外，如果你使用 [CGroup v2](/zh-cn/docs/concepts/architecture/cgroups)，
则应用 `systemd` CGroup 驱动取代 `cgroupfs`。

### systemd CGroup 驱动 {#systemd-cgroup-driver}

当某个 Linux 系统发行版使用 [systemd](https://www.freedesktop.org/wiki/Software/systemd/)
作为其初始化系统时，初始化进程会生成并使用一个 root 控制组（`cgroup`），并充当 CGroup 管理器。

systemd 与 CGroup 集成紧密，并将为每个 systemd 单元分配一个 CGroup。
因此，如果你 `systemd` 用作初始化系统，同时使用 `cgroupfs` 驱动，则系统中会存在两个不同的 CGroup 管理器。

同时存在两个 CGroup 管理器将造成系统中针对可用的资源和使用中的资源出现两个视图。某些情况下，
将 kubelet 和容器运行时配置为使用 `cgroupfs`、但为剩余的进程使用 `systemd`
的那些节点将在资源压力增大时变得不稳定。

当 systemd 是选定的初始化系统时，缓解这个不稳定问题的方法是针对 kubelet 和容器运行时将
`systemd` 用作 CGroup 驱动。

要将 `systemd` 设置为 CGroup 驱动，需编辑 [`KubeletConfiguration`](/zh-cn/docs/tasks/administer-cluster/kubelet-config-file/)
的 `cgroupDriver` 选项，并将其设置为 `systemd`。例如：

```yaml
apiVersion: kubelet.config.k8s.io/v1beta1
kind: KubeletConfiguration
...
cgroupDriver: systemd
```

如果你将 `systemd` 配置为 kubelet 的 CGroup 驱动，你也必须将 `systemd`
配置为容器运行时的 CGroup 驱动。参阅容器运行时文档，了解指示说明。例如：

*  [containerd](#containerd-systemd)
*  [CRI-O](#cri-o)

在 Kubernetes  中，启用 `KubeletCgroupDriverFromCRI`
[特性门控](/zh-cn/docs/reference/command-line-tools-reference/feature-gates/)结合支持
`RuntimeConfig` CRI RPC 的容器运行时，kubelet 会自动从运行时检测适当的 CGroup
驱动程序，并忽略 kubelet 配置中的 `cgroupDriver` 设置。

然而，较旧版本的容器运行时（特别是 containerd 1.y 及以下版本）
不支持 `RuntimeConfig` CRI RPC，可能无法正确响应此查询。
因此，kubelet 会回退到使用其自身的 `--cgroup-driver` 标志中的值。

在 Kubernetes 1.38 中，这种回退行为将被移除，旧版本的 containerd
将无法与新版本的 kubelet 一起工作。

注意：更改已加入集群的节点的 CGroup 驱动是一项敏感的操作。
如果 kubelet 已经使用某 CGroup 驱动的语义创建了 Pod，更改运行时以使用别的
CGroup 驱动，当为现有 Pod 重新创建 PodSandbox 时会产生错误。
重启 kubelet 也可能无法解决此类问题。

如果你有切实可行的自动化方案，使用其他已更新配置的节点来替换该节点，
或者使用自动化方案来重新安装。

## CRI 版本支持 {#cri-versions}

你的容器运行时必须支持 v1 版本的容器运行时接口。

Kubernetes [从 v1.26 开始](/zh-cn/blog/2022/11/18/upcoming-changes-in-kubernetes-1-26/#cri-api-removal)仅支持
v1 版本的 CRI API。如果某个容器运行时不支持 v1 API，kubelet 将无法注册为一个节点。

## 容器运行时

### containerd

本节概述了使用 containerd 作为 CRI 运行时的必要步骤。

要在系统上安装 containerd，请按照[开始使用 containerd](https://github.com/containerd/containerd/blob/main/docs/getting-started.md)
的说明进行操作。创建有效的 `config.toml` 配置文件后返回此步骤。

你可以在路径 `/etc/containerd/config.toml` 下找到此文件。

你可以在路径 `C:\Program Files\containerd\config.toml` 下找到此文件。

在 Linux 上，containerd 的默认 CRI 套接字是 `/run/containerd/containerd.sock`。
在 Windows 上，默认 CRI 端点是 `npipe://./pipe/containerd-containerd`。

#### 配置 `systemd` CGroup 驱动 {#containerd-systemd}

要在 `/etc/containerd/config.toml` 中将 `runc` 配置为使用 `systemd` CGroup 驱动，
请根据你使用的 Containerd 版本设置以下配置：

Containerd 1.x 版本：

```
[plugins."io.containerd.grpc.v1.cri".containerd.runtimes.runc]
  ...
  [plugins."io.containerd.grpc.v1.cri".containerd.runtimes.runc.options]
    SystemdCgroup = true
```

Containerd versions 2.x 版本：

```
[plugins.'io.containerd.cri.v1.runtime'.containerd.runtimes.runc]
  ...
  [plugins.'io.containerd.cri.v1.runtime'.containerd.runtimes.runc.options]
    SystemdCgroup = true
```

如果你使用 [CGroup v2](/zh-cn/docs/concepts/architecture/cgroups)，则推荐 `systemd` CGroup 驱动。

如果你从软件包（例如，RPM 或者 `.deb`）中安装 containerd，你可能会发现其中默认禁止了
CRI 集成插件。

你需要启用 CRI 支持才能在 Kubernetes 集群中使用 containerd。
要确保 `cri` 没有出现在 `/etc/containerd/config.toml` 文件中 `disabled_plugins`
列表内。如果你更改了这个文件，也请记得要重启 `containerd`。

如果你在初次安装集群后或安装 CNI 后遇到容器崩溃循环，则随软件包提供的 containerd
配置可能包含不兼容的配置参数。考虑按照
[getting-started.md](https://github.com/containerd/containerd/blob/main/docs/getting-started.md#advanced-topics)
中指定的 `containerd config default > /etc/containerd/config.toml` 重置 containerd
配置，然后相应地设置上述配置参数。

如果你应用此更改，请确保重新启动 containerd：

```shell
sudo systemctl restart containerd
```

在 Kubernetes v1.28 中，你可以启用 CGroup 驱动程序的自动检测的 Alpha 级别特性。
详情参阅 [systemd CGroup 驱动](#systemd-cgroup-driver)。

#### 重载沙箱（pause）镜像    {#override-pause-image-containerd}

在你的 [containerd 配置](https://github.com/containerd/containerd/blob/main/docs/cri/config.md)中，
你可以通过设置以下选项重载沙箱镜像：

```toml
[plugins."io.containerd.grpc.v1.cri"]
  sandbox_image = "registry.k8s.io/pause:3.10"
```

一旦你更新了这个配置文件，可能就同样需要重启
`containerd`：`systemctl restart containerd`。

### CRI-O

本节包含安装 CRI-O 作为容器运行时的必要步骤。

要安装 CRI-O，请按照
[CRI-O 安装说明](https://github.com/cri-o/packaging/blob/main/README.md#usage)执行操作。

#### cgroup 驱动   {#cgroup-driver}

CRI-O 默认使用 systemd CGroup 驱动，这对你来说可能工作得很好。
要切换到 `cgroupfs` CGroup 驱动，请编辑 `/etc/crio/crio.conf` 或在
`/etc/crio/crio.conf.d/02-cgroup-manager.conf` 中放置一个插入式配置，例如：

```toml
[crio.runtime]
conmon_cgroup = "pod"
cgroup_manager = "cgroupfs"
```

你还应该注意当使用 CRI-O 时，并且 CRI-O 的 CGroup 设置为 `cgroupfs` 时，必须将 `conmon_cgroup` 设置为值 `pod`。
通常需要保持 kubelet 的 CGroup 驱动配置（通常通过 kubeadm 完成）和 CRI-O 同步。

在 Kubernetes v1.28 中，你可以启用 CGroup 驱动程序的自动检测的 Alpha 级别特性。
详情参阅 [systemd CGroup 驱动](#systemd-cgroup-driver)。

对于 CRI-O，CRI 套接字默认为 `/var/run/crio/crio.sock`。

#### 重载沙箱（pause）镜像   {#override-pause-image-cri-o}

在你的 [CRI-O 配置](https://github.com/cri-o/cri-o/blob/main/docs/crio.conf.5.md)中，
你可以设置以下配置值：

```toml
[crio.image]
pause_image="registry.k8s.io/pause:3.10"
```

这一设置选项支持动态配置重加载来应用所做变更：`systemctl reload crio`。
也可以通过向 `crio` 进程发送 `SIGHUP` 信号来实现。

### Docker Engine {#docker}

以下操作假设你使用 [`cri-dockerd`](https://mirantis.github.io/cri-dockerd/) 适配器来将
Docker Engine 与 Kubernetes 集成。

1. 在你的每个节点上，遵循[安装 Docker Engine](https://docs.docker.com/engine/install/#server)
   指南为你的 Linux 发行版安装 Docker。

2. 请按照文档中的安装部分指示来安装
   [`cri-dockerd`](https://mirantis.github.io/cri-dockerd/usage/install)。

对于 `cri-dockerd`，默认情况下，CRI 套接字是 `/run/cri-dockerd.sock`。

### Mirantis 容器运行时 {#mcr}

[Mirantis Container Runtime](https://docs.mirantis.com/mcr/25.0/overview.html)（MCR）
是一种商用容器运行时，以前称为 Docker 企业版。
你可以使用 MCR 中包含的开源 [`cri-dockerd`](https://mirantis.github.io/cri-dockerd/)
组件将 Mirantis Container Runtime 与 Kubernetes 一起使用。

要了解有关如何安装 Mirantis Container Runtime 的更多信息，
请访问 [MCR 部署指南](https://docs.mirantis.com/mcr/25.0/install.html)。

检查名为 `cri-docker.socket` 的 systemd 单元以找出 CRI 套接字的路径。

#### 重载沙箱（pause）镜像   {#override-pause-image-cri-dockerd-mcr}

`cri-dockerd` 适配器能够接受指定用作 Pod 的基础容器的容器镜像（“pause 镜像”）作为命令行参数。
要使用的命令行参数是 `--pod-infra-container-image`。

##

除了容器运行时，你的集群还需要有效的[网络插件](/zh-cn/docs/concepts/cluster-administration/networking/#how-to-implement-the-kubernetes-network-model)。
