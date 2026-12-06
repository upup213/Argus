> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/param-kind-v1-admissionregistration.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: admissionregistration.k8s.io/v1`

`import "k8s.io/api/admissionregistration/v1"`

## ParamKind {#ParamKind}

ParamKind 是由 Group、Kind 和 Version 组成的元组。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiVersion</code><br/><em>string</em></td>
      <td>

      apiVersion 是资源所属的 API 组版本，格式为
      "group/version"。必填项。
      </td>
    </tr>
    <tr>
      <td><code>kind</code><br/><em>string</em></td>
      <td>

      kind 是资源所属的 API 类型。必填。
      </td>
    </tr>
  </tbody>
</table>
