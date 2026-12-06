> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/node/kernel-version-requirements.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

许多特性依赖于特定的内核功能，并且有最低的内核版本要求。
然而，单纯依赖内核版本号可能不足以满足某些操作系统发行版，
因为像 RHEL、Ubuntu 和 SUSE 等发行版的维护者们通常会将选定的特性反向移植到较旧的内核版本（保留较旧的内核版本）。

## Pod sysctl   {#pod-sysctls}

在 Linux 中，`sysctl()` 系统调用在运行时配置内核参数。
你可以使用名为 `sysctl` 的命令行工具来配置这些参数，许多参数通过 `proc` 文件系统暴露。

某些 sysctl 仅可用于足够新的内核上。

以下 sysctl 具有最低的内核版本要求，
并在[安全集](/zh-cn/docs/tasks/administer-cluster/sysctl-cluster/#safe-and-unsafe-sysctls)中得到了支持：

- `net.ipv4.ip_local_reserved_ports`（自 Kubernetes 1.27 起，需要内核 3.16+）。
- `net.ipv4.tcp_keepalive_time`（自 Kubernetes 1.29 起，需要内核 4.5+）。
- `net.ipv4.tcp_fin_timeout`（自 Kubernetes 1.29 起，需要内核 4.6+）。
- `net.ipv4.tcp_keepalive_intvl`（自 Kubernetes 1.29 起，需要内核 4.5+）。
- `net.ipv4.tcp_keepalive_probes`（自 Kubernetes 1.29 起，需要内核 4.5+）。
- `net.ipv4.tcp_syncookies`（自内核 4.6+ 添加了命名空间作用域）。
- `net.ipv4.tcp_rmem`（自 Kubernetes 1.32，需要内核 4.15+）。
- `net.ipv4.tcp_wmem`（自 Kubernetes 1.32，需要内核 4.15+）。
- `net.ipv4.tcp_slow_start_after_idle`（自 Kubernetes 1.37，需要内核 4.15+）。
- `net.ipv4.tcp_notsent_lowat`（自 Kubernetes 1.37，需要内核 4.6+）。
- `net.ipv4.vs.conn_reuse_mode`（用于 `ipvs` 代理模式，需要内核 4.1+）。

### kube proxy `nftables` 代理模式   {#kube-proxy-nftables-proxy-mode}

对于 Kubernetes ，kube-proxy 的
[`nftables` 模式](/zh-cn/docs/reference/networking/virtual-ips/#proxy-mode-nftables)要求
nft 命令行工具为 v1.0.1 或更高版本，要求内核为 v5.13 或更高版本。

出于测试/开发目的，你可以使用较旧的内核，如果你在 kube-proxy
配置中设置 `nftables.skipKernelVersionCheck` 选项，
最老可以回溯到 v5.4。但在生产环境中不推荐这样做，因为这可能会导致系统上其他
nftables 用户出现问题。

## v2 控制组   {#version2-control-groups}

Kubernetes 对 CGroup v1 的支持从 v1.31 开始处于维护模式；推荐使用 CGroup v2。
在 [Linux 5.8](https://github.com/torvalds/linux/commit/4a7e89c5ec0238017a757131eb9ab8dc111f961c)
中，为了方便使用，系统层面的 `cpu.stat` 文件被添加到根 CGroup。

在 runc 文档中，不推荐使用低于 5.2 的内核，因为其缺少冻结特性。

## 压力阻塞信息（PSI）{#requirements-psi}

Linux 内核 v4.20 及更高版本支持[压力阻塞信息](/zh-cn/docs/reference/instrumentation/node-metrics#psi)，
但需要以下配置：

- 内核必须使用 `CONFIG_PSI=y` 选项进行编译（大多数现代发行版默认启用此选项）。
  你可以通过运行 `zgrep CONFIG_PSI /proc/config.gz` 来检查内核的配置。
- 某些 Linux 发行版可能会将 PSI 编译进内核，但默认情况下是禁用的。
  如果是这样，你需要在启动时通过向内核命令行添加 `psi=1` 参数来启用它。

## 其他内核要求   {#requirements-other}

某些特性可能依赖于新的内核功能并具有特定的内核要求：

1. [递归只读挂载](/zh-cn/docs/concepts/storage/volumes/#recursive-read-only-mounts)：
   这是通过应用 `MOUNT_ATTR_RDONLY` 属性和 `AT_RECURSIVE` 标志来实现的，使用的是在 Linux
   内核 v5.12 中添加的 `mount_setattr`(2)。
2. Pod 用户命名空间支持需要最低内核版本 6.5+，参阅
   [KEP-127](https://github.com/kubernetes/enhancements/blob/master/keps/sig-node/127-user-namespaces/README.md)。
3. 对于[节点系统交换](/zh-cn/docs/concepts/architecture/nodes/#swap-memory)，
   直到内核 6.3 才支持将 tmpfs 设置为 `noswap`。

## Linux 内核长期维护   {#linux-kernel-long-term-maintenance}

你可以在 [kernel.org](https://www.kernel.org/category/releases.html)
找到活动的内核版本。

通常会提供多个**长期维护**内核版本，用于将 Bug 修复反向移植到较旧的内核树。
特别是对于较旧的树，只有重要的 Bug 修复才会被应用到此类内核，这些内核通常不会频繁发布新版本。
请参阅 Linux 内核网站，了解 **Longterm** 类别中的[发布列表](https://www.kernel.org/category/releases.html)。

##

- 查阅 [sysctl](/zh-cn/docs/tasks/administer-cluster/sysctl-cluster/) 以获取更多细节。
- 允许在 [nftables 模式](/zh-cn/docs/reference/networking/virtual-ips/#proxy-mode-nftables)下运行 kube-proxy。
- 参阅 [CGroup v2](/zh-cn/docs/concepts/architecture/cgroups/)。
