> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/field-selector-requirement-v1-meta.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: meta/v1`

`import "k8s.io/apimachinery/pkg/apis/meta/v1"`

## FieldSelectorRequirement {#FieldSelectorRequirement}

FieldSelectorRequirement 是一种选择器，包含键（key）、值（values）
以及用于关联键与值的运算符（operator）。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>key</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      key 是选择器应用的字段选择器键。
      </td>
    </tr>
    <tr>
      <td><code>operator</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      operator 表示键与值之间的关系。有效运算符包括
      In、NotIn、Exists、DoesNotExist。
      运算符列表可能会在未来扩展。
      </td>
    </tr>
    <tr>
      <td><code>values</code><br/><em>string array</em></td>
      <td>

      values 是一个字符串值数组。如果运算符是 In 或 NotIn，则 values
      数组必须非空；如果运算符是 Exists 或 DoesNotExist，则 values 数组必须为空。
      </td>
    </tr>
  </tbody>
</table>
