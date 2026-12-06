> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/non-resource-attributes-v1-authorization.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: authorization.k8s.io/v1`

`import "k8s.io/api/authorization/v1"`

## NonResourceAttributes {#NonResourceAttributes}

NonResourceAttributes 包含了可供授权器（Authorizer）接口用于非资源请求的授权属性。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>path</code><br/><em>string</em></td>
      <td>

      path 是请求的 URL 路径
      </td>
    </tr>
    <tr>
      <td><code>verb</code><br/><em>string</em></td>
      <td>

      verb 是标准的 HTTP 动词
      </td>
    </tr>
  </tbody>
</table>
