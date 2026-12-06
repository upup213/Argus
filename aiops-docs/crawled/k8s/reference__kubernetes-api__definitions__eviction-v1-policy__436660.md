> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/eviction-v1-policy.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: policy/v1`

`import "k8s.io/api/policy/v1"`

## Eviction {#Eviction}

Eviction 操作会根据特定的策略和安全约束，将 Pod 从其所在节点上驱逐。
这是 Pod 的一个子资源。可以通过向 `.../pods/<pod name>/evictions`
发送 POST 请求来发起此类驱逐操作。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiVersion</code><br/><em>string</em></td>
      <td>

      apiVersion 定义了该对象表示形式的版本化模式（schema）。
      服务器应将已识别的模式转换为最新的内部值，并可拒绝无法识别的值。
      更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#resources
      </td>
    </tr>
    <tr>
      <td><code>deleteOptions</code><br/><em><a href="">DeleteOptions</a></em></td>
      <td>

      可以提供 deleteOptions。
      </td>
    </tr>
    <tr>
      <td><code>kind</code><br/><em>string</em></td>
      <td>

      kind 是一个字符串值，用于标识该对象所代表的 REST 资源。
      服务器可以根据客户端提交请求的端点推断出该值。该字段不可更新。
      采用驼峰命名法（CamelCase）。
      更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds
      </td>
    </tr>
    <tr>
      <td><code>metadata</code><br/><em><a href="">ObjectMeta</a></em></td>
      <td>

      objectMeta 描述了正在被驱逐的 Pod。
      </td>
    </tr>
  </tbody>
</table>
