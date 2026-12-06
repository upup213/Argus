> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init-phase.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`kubeadm init phase` 能让你调用引导过程的原子步骤。
因此，如果你希望自定义应用，则可以让 kubeadm 做一些工作，然后你再填补空白。

`kubeadm init phase` 与
[kubeadm init 工作流](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init/#init-workflow)一致，
后台都使用相同的代码。

## kubeadm init phase preflight {#cmd-phase-preflight}

使用此命令可以在控制面节点上执行启动前检查。

## kubeadm init phase certs {#cmd-phase-certs}

此阶段可用于创建 kubeadm 所需的所有证书。

## kubeadm init phase kubeconfig {#cmd-phase-kubeconfig}

你可以通过调用 `all` 子命令来创建所有必需的 kubeconfig 文件，或者分别调用这些 kubeconfig 文件。

## kubeadm init phase etcd {#cmd-phase-etcd}

使用以下阶段基于静态 Pod 文件创建本地 etcd 实例。

## kubeadm init phase control-plane {#cmd-phase-control-plane}

使用此阶段，你可以为控制面组件创建所有必需的静态 Pod 文件。

## kubeadm init phase kubelet-start {#cmd-phase-kubelet-start}

此阶段将写入 kubelet 配置文件和环境文件，然后启动 kubelet。

## kubeadm init phase wait-control-plane {#cmd-phase-wait-control-plane}

在此阶段，kubeadm 将等待控制面组件启动完成。

## kubeadm init phase upload-config {#cmd-phase-upload-config}

你可以使用此命令将 kubeadm 配置上传到集群，或者使用
[kubeadm config](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-config/)。

## kubeadm init phase upload-certs {#cmd-phase-upload-certs}

使用以下阶段将控制面证书上传到集群。默认情况下，证书和加密密钥会在两个小时后过期。

## kubeadm init phase mark-control-plane {#cmd-phase-mark-control-plane}

使用以下阶段来给作为控制面的节点打标签并记录污点。

## kubeadm init phase bootstrap-token {#cmd-phase-bootstrap-token}

使用以下阶段来配置引导令牌。

## kubeadm init phase kubelet-finalize {#cmd-phase-kubelet-finalize-all}

使用以下阶段在 TLS 引导后更新与 kubelet 相关的设置。
你可以使用 `all` 子命令来运行所有的 `kubelet-finalize` 阶段。

## kubeadm init phase bootstrap-token {#cmd-phase-bootstrap-token}

使用以下阶段来配置引导令牌。

## kubeadm init phase addon {#cmd-phase-addon}

你可以使用 `all` 子命令安装所有可用的插件，或者有选择性地安装这些插件。

## kubeadm init phase show-join-command {#cmd-phase-show-join-command}

显示一个可与 `kubeadm join` 一起使用的命令。

有关 `v1beta4` 配置中每个字段的更多详细信息，可以访问
[API](/zh-cn/docs/reference/config-api/kubeadm-config.v1beta3/)。

##

* [kubeadm init](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init/)
  引导 Kubernetes 控制面节点
* [kubeadm join](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join/)
  将节点加入到集群
* [kubeadm reset](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-reset/)
  恢复通过 `kubeadm init` 或 `kubeadm join` 操作对主机所做的任何更改
* [kubeadm alpha](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-alpha/)
  尝试实验性功能
