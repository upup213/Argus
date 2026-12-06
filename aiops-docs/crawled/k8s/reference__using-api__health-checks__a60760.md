> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/using-api/health-checks.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

Kubernetes  提供 API 端点以指示 API 服务器的当前状态。
本文描述了这些 API 端点，并说明如何使用。

## API 健康端点  {#api-endpoints-for-health}

Kubernetes API 服务器提供 3 个 API 端点（`healthz`、`livez` 和 `readyz`）来表明 API 服务器的当前状态。
`healthz` 端点已被弃用（自 Kubernetes v1.16 起），你应该使用更为明确的 `livez` 和 `readyz` 端点。
`livez` 端点可与 `--livez-grace-period`
[标志](/zh-cn/docs/reference/command-line-tools-reference/kube-apiserver)一起使用，
来指定启动持续时间。
为了正常关机，你可以使用 `/readyz` 端点并指定 `--shutdown-delay-duration`
[标志](/zh-cn/docs/reference/command-line-tools-reference/kube-apiserver)。
检查 API 服务器的 `healthz`/`livez`/`readyz` 端点的机器应依赖于 HTTP 状态代码。
状态码 `200` 表示 API 服务器是 `healthy`、`live` 还是 `ready`，具体取决于所调用的端点。
以下更详细的选项供操作人员使用，用来调试其集群或了解 API 服务器的状态。

这些端点与 Kubernetes
[HTTP 探测](/zh-cn/docs/concepts/workloads/pods/probes/#http-probes)的特性相对应：

* **livez**：使用此端点来确定是否需要重启 API 服务器。
  如果 `/livez` 返回失败状态码（例如 500），则表示 API 服务器可能处于不可恢复的状态，
  例如死锁，需要重启。

* **readyz**：使用此端点来确定 API 服务器是否已准备好接受流量。
  如果 `/readyz` 返回失败状态码，则表示服务器仍在初始化或暂时无法处理请求
  （例如，正在等待 etcd 可用），此时应将流量路由到其他服务器。

以下示例将显示如何与运行状况 API 端点进行交互。

对于所有端点，都可以使用 `verbose` 参数来打印检查项以及检查状态。
这对于操作人员调试 API 服务器的当前状态很有用，这些不打算给机器使用：

```shell
curl -k https://localhost:6443/livez?verbose
```

或从具有身份验证的远程主机：

```shell
kubectl get --raw='/readyz?verbose'
```

输出将如下所示：

```
[+]ping ok
[+]log ok
[+]etcd ok
[+]poststarthook/start-kube-apiserver-admission-initializer ok
[+]poststarthook/generic-apiserver-start-informers ok
[+]poststarthook/start-apiextensions-informers ok
[+]poststarthook/start-apiextensions-controllers ok
[+]poststarthook/crd-informer-synced ok
[+]poststarthook/bootstrap-controller ok
[+]poststarthook/rbac/bootstrap-roles ok
[+]poststarthook/scheduling/bootstrap-system-priority-classes ok
[+]poststarthook/start-cluster-authentication-info-controller ok
[+]poststarthook/start-kube-aggregator-informers ok
[+]poststarthook/apiservice-registration-controller ok
[+]poststarthook/apiservice-status-available-controller ok
[+]poststarthook/kube-apiserver-autoregistration ok
[+]autoregister-completion ok
[+]poststarthook/apiservice-openapi-controller ok
healthz check passed
```

Kubernetes API 服务器也支持排除特定的检查项。
查询参数也可以像以下示例一样进行组合：

```shell
curl -k 'https://localhost:6443/readyz?verbose&exclude=etcd'
```

输出显示排除了 `etcd` 检查：

```
[+]ping ok
[+]log ok
[+]etcd excluded: ok
[+]poststarthook/start-kube-apiserver-admission-initializer ok
[+]poststarthook/generic-apiserver-start-informers ok
[+]poststarthook/start-apiextensions-informers ok
[+]poststarthook/start-apiextensions-controllers ok
[+]poststarthook/crd-informer-synced ok
[+]poststarthook/bootstrap-controller ok
[+]poststarthook/rbac/bootstrap-roles ok
[+]poststarthook/scheduling/bootstrap-system-priority-classes ok
[+]poststarthook/start-cluster-authentication-info-controller ok
[+]poststarthook/start-kube-aggregator-informers ok
[+]poststarthook/apiservice-registration-controller ok
[+]poststarthook/apiservice-status-available-controller ok
[+]poststarthook/kube-apiserver-autoregistration ok
[+]autoregister-completion ok
[+]poststarthook/apiservice-openapi-controller ok
[+]shutdown ok
healthz check passed
```

## 独立健康检查  {#individual-health-check}

每个单独的健康检查都会公开一个 HTTP 端点，并且可以单独检查。
单个运行状况检查的模式为 `/livez/<healthcheck-name>` 或 `/readyz/<healthcheck-name>`，
其中 `livez` 和 `readyz` 分别表明你要检查的是 API 服务器是否存活或就绪。
`<healthcheck-name>` 的路径可以通过上面的 `verbose` 参数发现 ，并采用 `[+]` 和 `ok` 之间的路径。
这些单独的健康检查不应由机器使用，但对于操作人员调试系统而言，是有帮助的：

```shell
curl -k https://localhost:6443/livez/etcd
```
