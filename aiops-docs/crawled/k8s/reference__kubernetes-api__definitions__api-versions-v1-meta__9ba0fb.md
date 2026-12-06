> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/api-versions-v1-meta.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: meta/v1`

`import "k8s.io/apimachinery/pkg/apis/meta/v1"`

## APIVersions {#APIVersions}

apiVersions 列出了可用的版本，以便客户端能够发现位于
`/api`（即旧版 v1 API 的根路径）处的 API。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiVersion</code><br/><em>string</em></td>
      <td>

      apiVersions 定义了该对象表示形式的版本化模式（schema）。
      服务器应将已识别的模式转换为最新的内部值，并可拒绝无法识别的值。
      更多信息：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#resources
      </td>
    </tr>
    <tr>
      <td><code>kind</code><br/><em>string</em></td>
      <td>

      kind 是一个字符串值，用于标识该对象所代表的 REST 资源。
      服务器可以根据客户端提交请求的端点推断出该值。
      该字段不可更新。采用驼峰命名法（CamelCase）。
      更多信息请参阅：
      https://git.k8s.io/community/contributors/devel/sig-architecture/api-conventions.md#types-kinds
      </td>
    </tr>
    <tr>
      <td><code>serverAddressByClientCIDRs</code>&nbsp;<strong>*</strong><br/><em><a href="">ServerAddressByClientCIDR array</a></em></td>
      <td>

      这是一个将客户端 CIDR 映射到负责该组服务的服务器地址的映射表，
      旨在帮助客户端以网络效率最高的方式连接到服务器。客户端可根据自身匹配的
      CIDR 选择相应的服务器地址；若存在多个匹配项，客户端应使用最长匹配的 CIDR。
      服务器仅返回其判定为客户端能够匹配的 CIDR。例如：如果客户端通过内部 IP 访问服务器，
      主节点（master）将仅返回内部 IP CIDR。服务器按以下顺序检查请求头或属性以获取客户端
      IP：`X-Forwarded-For` 头部、`X-Real-Ip` 头部或 `request.RemoteAddr`。
      </td>
    </tr>
    <tr>
      <td><code>versions</code>&nbsp;<strong>*</strong><br/><em>string array</em></td>
      <td>

      versions 是可用的 API 版本。
      </td>
    </tr>
  </tbody>
</table>
