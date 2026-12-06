> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/typed-local-object-reference-v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: v1`

`import "k8s.io/api/core/v1"`

## TypedLocalObjectReference {#TypedLocalObjectReference}

TypedLocalObjectReference 包含足够的信息，使你能够在同一命名空间内定位所引用的类型化对象。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiGroup</code><br/><em>string</em></td>
      <td>

      apiGroup 是所引用资源所属的 API 组。如果未指定 apiGroup，则指定的 kind
      必须属于核心 API 组。对于任何其他第三方类型，必须指定 apiGroup。
      </td>
    </tr>
    <tr>
      <td><code>kind</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      kind 是所引用资源的类型。
      </td>
    </tr>
    <tr>
      <td><code>name</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      name 是所引用资源的名称。
      </td>
    </tr>
  </tbody>
</table>
