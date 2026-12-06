> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/typed-local-object-reference-v1alpha2-scheduling.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: scheduling.k8s.io/v1alpha2`

`import "k8s.io/api/scheduling/v1alpha2"`

## TypedLocalObjectReference {#TypedLocalObjectReference}

TypedLocalObjectReference 允许引用同一命名空间内的类型化对象。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>apiGroup</code><br/><em>string</em></td>
      <td>

      apiGroup 是所引用资源所属的 API 组。如果 apiGroup 为空，则指定的 kind 必须属于核心 API 组。
      对于任何其他第三方类型，必须设置 apiGroup。该值必须符合 DNS 子域名的格式要求。
      </td>
    </tr>
    <tr>
      <td><code>kind</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      kind 是所引用资源的类型。它必须是一个路径段名称。
      </td>
    </tr>
    <tr>
      <td><code>name</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      name 是所引用资源的名称。它必须是一个路径段名称。
      </td>
    </tr>
  </tbody>
</table>
