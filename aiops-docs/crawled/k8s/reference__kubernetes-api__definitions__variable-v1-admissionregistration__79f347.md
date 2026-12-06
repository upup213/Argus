> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/kubernetes-api/definitions/variable-v1-admissionregistration.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

`apiVersion: admissionregistration.k8s.io/v1`

`import "k8s.io/api/admissionregistration/v1"`

## Variable {#Variable}

Variable 是指用于组合的变量定义；Variable 被定义为一种具名表达式。

<hr>

<table>
  <thead><tr><th>字段</th><th>描述</th></tr></thead>
  <tbody>
    <tr>
      <td><code>expression</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      expression 是将被求值并作为变量值的表达式。
      该 CEL 表达式可以访问与“验证”（Validation）中的 CEL 表达式相同的标识符。
      </td>
    </tr>
    <tr>
      <td><code>name</code>&nbsp;<strong>*</strong><br/><em>string</em></td>
      <td>

      name 是变量的名称。该名称必须是合法的 CEL 标识符，且在所有变量中必须唯一。
      该变量可在其他表达式中通过 `variables` 进行访问；
      例如，如果名称为 "foo"，则该变量可通过 `variables.foo` 访问。
      </td>
    </tr>
  </tbody>
</table>
