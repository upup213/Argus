> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-config.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

在 `kubeadm init` 执行期间，kubeadm 将 `ClusterConfiguration` 对象上传
到你的集群的 `kube-system` 名字空间下名为 `kubeadm-config` 的 ConfigMap 对象中。
然后在 `kubeadm join`、`kubeadm reset` 和 `kubeadm upgrade` 执行期间读取此配置。

你可以使用 `kubeadm config print` 命令打印默认静态配置，
kubeadm 运行 `kubeadm init` and `kubeadm join` 时将使用此配置。

此命令的输出旨在作为示例。你必须手动编辑此命令的输出来适配你的设置。
删除你不确定的字段，kubeadm 将通过检查主机来尝试在运行时给它们设默认值。

更多有关 `init` 和 `join`
的信息请浏览[使用带配置文件的 kubeadm init](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init/#config-file)
或[使用带配置文件的 kubeadm join](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join/#config-file)。

有关使用 kubeadm 的配置 API 的更多信息，
请浏览[使用 kubeadm API 来自定义组件](/zh-cn/docs/setup/production-environment/tools/kubeadm/control-plane-flags)。

你可以使用 `kubeadm config migrate` 来转换旧配置文件，
把其中已弃用的 API 版本更新为受支持的 API 版本。

`kubeadm config validate` 可用于验证配置文件。

`kubeadm config images list` 和 `kubeadm config images pull` 可以用来列出和拉取 kubeadm 所需的镜像。

## kubeadm config print {#cmd-config-print}

## kubeadm config print init-defaults {#cmd-config-print-init-defaults}

## kubeadm config print join-defaults {#cmd-config-print-join-defaults}

## kubeadm config migrate {#cmd-config-migrate}

## kubeadm config validate {#cmd-config-validate}

## kubeadm config images list {#cmd-config-images-list}

## kubeadm config images pull {#cmd-config-images-pull}

##

* [kubeadm upgrade](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-upgrade/)
  将 Kubernetes 集群升级到更新的版本
