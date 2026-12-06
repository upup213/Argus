> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-certs.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`kubeadm certs` 提供管理证书的工具。关于如何使用这些命令的细节，
可参见[使用 kubeadm 管理证书](/zh-cn/docs/tasks/administer-cluster/kubeadm/kubeadm-certs/)。

## kubeadm certs {#cmd-certs}

用来操作 Kubernetes 证书的一组命令。

## kubeadm certs renew {#cmd-certs-renew}

你可以使用 `all` 子命令来续订所有 Kubernetes 证书，也可以选择性地续订部分证书。更多的相关细节，
可参见[手动续订证书](/zh-cn/docs/tasks/administer-cluster/kubeadm/kubeadm-certs/#manual-certificate-renewal)。

## kubeadm certs certificate-key {#cmd-certs-certificate-key}

此命令可用来生成一个新的控制面证书密钥。密钥可以作为 `--certificate-key`
标志的取值传递给 [`kubeadm init`](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init)
和 [`kubeadm join`](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join)
命令，从而在添加新的控制面节点时能够自动完成证书复制。

## kubeadm certs check-expiration {#cmd-certs-check-expiration}

此命令检查 kubeadm 所管理的本地 PKI 中的证书是否以及何时过期。更多的相关细节，
可参见[检查证书过期](/zh-cn/docs/tasks/administer-cluster/kubeadm/kubeadm-certs/#check-certificate-expiration)。

## kubeadm certs generate-csr {#cmd-certs-generate-csr}

此命令可用来为所有控制面证书和 kubeconfig 文件生成密钥和 CSR（签名请求）。
用户可以根据自身需要选择 CA 为 CSR 签名。要了解如何使用该命令的更多信息，
请参阅[签署由 kubeadm 生成的证书签名请求（CSR）](/zh-cn/docs/tasks/administer-cluster/kubeadm/kubeadm-certs#signing-csr)。

##

* 用来启动引导 Kubernetes 控制面节点的
  [kubeadm init](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-init/)
  命令
* 用来将节点连接到集群的
  [kubeadm join](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-join/)
  命令
* 用来回滚 `kubeadm init` 或 `kubeadm join` 对当前主机所做修改的
  [kubeadm reset](/zh-cn/docs/reference/setup-tools/kubeadm/kubeadm-reset/)
  命令
